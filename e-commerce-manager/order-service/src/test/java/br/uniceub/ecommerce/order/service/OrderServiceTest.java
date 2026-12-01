package br.uniceub.ecommerce.order.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import br.uniceub.ecommerce.order.client.InventoryClient;
import br.uniceub.ecommerce.order.client.ProductClient;
import br.uniceub.ecommerce.order.client.ProductInfo;
import br.uniceub.ecommerce.order.domain.Order;
import br.uniceub.ecommerce.order.domain.OrderStatus;
import br.uniceub.ecommerce.order.exception.DownstreamUnavailableException;
import br.uniceub.ecommerce.order.exception.InvalidStatusTransitionException;
import br.uniceub.ecommerce.order.exception.OrderNotFoundException;
import br.uniceub.ecommerce.order.exception.ProductUnavailableException;
import br.uniceub.ecommerce.order.exception.StockUnavailableException;
import br.uniceub.ecommerce.order.repository.OrderRepository;
import br.uniceub.ecommerce.order.web.OrderItemRequest;
import br.uniceub.ecommerce.order.web.OrderRequest;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderServiceTest {

    @Mock OrderRepository repository;
    @Mock ProductClient productClient;
    @Mock InventoryClient inventoryClient;
    OrderService service;

    @BeforeEach
    void setUp() {
        service = new OrderService(repository, productClient, inventoryClient, new SimpleMeterRegistry());
        // save() simula o banco: atribui id na primeira gravacao e devolve a mesma instancia.
        when(repository.save(any(Order.class))).thenAnswer(i -> {
            Order o = i.getArgument(0);
            if (o.getId() == null) setId(o, 42L);
            return o;
        });
        when(productClient.get(1L)).thenReturn(new ProductInfo(1L, "Camiseta", "CAM-001", new BigDecimal("49.90"), true));
        when(productClient.get(2L)).thenReturn(new ProductInfo(2L, "Tenis", "TEN-001", new BigDecimal("299.90"), true));
        when(productClient.get(3L)).thenReturn(new ProductInfo(3L, "Caneca", "CAN-001", new BigDecimal("24.90"), false));
    }

    private static void setId(Order o, Long id) {
        try {
            Field f = Order.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(o, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private OrderRequest request(OrderItemRequest... items) {
        return new OrderRequest("Maria", "maria@email.com", List.of(items));
    }

    private Order orderWithStatus(OrderStatus status) {
        Order o = new Order();
        setId(o, 7L);
        o.setStatus(status);
        when(repository.findById(7L)).thenReturn(Optional.of(o));
        return o;
    }

    @Test
    void createConfirmsOrderAndComputesTotalFromProductPrices() {
        Order o = service.create(request(new OrderItemRequest(1L, 2), new OrderItemRequest(2L, 1)));

        assertThat(o.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
        assertThat(o.getTotal()).isEqualByComparingTo("399.70"); // 2 x 49.90 + 299.90
        assertThat(o.getItems()).hasSize(2);
        verify(inventoryClient).reserve(eq(42L), any());
        verify(inventoryClient, never()).release(anyLong());
    }

    @Test
    void createMergesDuplicateProductLines() {
        Order o = service.create(request(new OrderItemRequest(1L, 2), new OrderItemRequest(1L, 3)));

        assertThat(o.getItems()).hasSize(1);
        assertThat(o.getItems().get(0).getQuantity()).isEqualTo(5);
    }

    @Test
    void createFailsWhenStockIsInsufficient() {
        doThrow(new StockUnavailableException("Estoque insuficiente")).when(inventoryClient).reserve(anyLong(), any());

        assertThatThrownBy(() -> service.create(request(new OrderItemRequest(1L, 99))))
                .isInstanceOf(StockUnavailableException.class);

        verify(repository, atLeastOnce()).save(argThat(o -> o.getStatus() == OrderStatus.FAILED
                && "Estoque insuficiente".equals(o.getFailureReason())));
        verify(inventoryClient, never()).release(anyLong());
    }

    @Test
    void createCompensatesWhenInventoryIsUnreachable() {
        doThrow(new DownstreamUnavailableException("inventory-service", new RuntimeException("timeout")))
                .when(inventoryClient).reserve(anyLong(), any());

        assertThatThrownBy(() -> service.create(request(new OrderItemRequest(1L, 1))))
                .isInstanceOf(DownstreamUnavailableException.class);

        verify(inventoryClient).release(42L);
        verify(repository, atLeastOnce()).save(argThat(o -> o.getStatus() == OrderStatus.FAILED));
    }

    @Test
    void compensationFailureDoesNotMaskOriginalError() {
        doThrow(new DownstreamUnavailableException("inventory-service", new RuntimeException("timeout")))
                .when(inventoryClient).reserve(anyLong(), any());
        doThrow(new DownstreamUnavailableException("inventory-service", new RuntimeException("still down")))
                .when(inventoryClient).release(anyLong());

        assertThatThrownBy(() -> service.create(request(new OrderItemRequest(1L, 1))))
                .isInstanceOf(DownstreamUnavailableException.class)
                .hasMessageContaining("inventory-service");
    }

    @Test
    void createRejectsInactiveProductWithoutTouchingInventory() {
        assertThatThrownBy(() -> service.create(request(new OrderItemRequest(3L, 1))))
                .isInstanceOf(ProductUnavailableException.class);

        verifyNoInteractions(inventoryClient);
        verify(repository, never()).save(any());
    }

    @Test
    void cancellingConfirmedOrderReleasesStock() {
        orderWithStatus(OrderStatus.CONFIRMED);

        Order o = service.updateStatus(7L, OrderStatus.CANCELLED);

        assertThat(o.getStatus()).isEqualTo(OrderStatus.CANCELLED);
        verify(inventoryClient).release(7L);
    }

    @Test
    void orderIsNotCancelledIfStockCannotBeReleased() {
        Order o = orderWithStatus(OrderStatus.CONFIRMED);
        doThrow(new DownstreamUnavailableException("inventory-service", new RuntimeException("down")))
                .when(inventoryClient).release(7L);

        assertThatThrownBy(() -> service.updateStatus(7L, OrderStatus.CANCELLED))
                .isInstanceOf(DownstreamUnavailableException.class);

        assertThat(o.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void happyPathShippedThenDelivered() {
        orderWithStatus(OrderStatus.CONFIRMED);
        assertThat(service.updateStatus(7L, OrderStatus.SHIPPED).getStatus()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(service.updateStatus(7L, OrderStatus.DELIVERED).getStatus()).isEqualTo(OrderStatus.DELIVERED);
        verifyNoInteractions(inventoryClient);
    }

    @Test
    void invalidTransitionsAreRejected() {
        orderWithStatus(OrderStatus.SHIPPED);
        assertThatThrownBy(() -> service.updateStatus(7L, OrderStatus.CANCELLED)).isInstanceOf(InvalidStatusTransitionException.class);
        assertThatThrownBy(() -> service.updateStatus(7L, OrderStatus.CONFIRMED)).isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void getThrowsWhenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(99L)).isInstanceOf(OrderNotFoundException.class);
    }
}
