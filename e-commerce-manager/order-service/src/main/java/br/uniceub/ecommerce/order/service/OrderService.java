package br.uniceub.ecommerce.order.service;

import br.uniceub.ecommerce.order.client.InventoryClient;
import br.uniceub.ecommerce.order.client.ProductClient;
import br.uniceub.ecommerce.order.client.ProductInfo;
import br.uniceub.ecommerce.order.client.ReservationItem;
import br.uniceub.ecommerce.order.domain.Order;
import br.uniceub.ecommerce.order.domain.OrderItem;
import br.uniceub.ecommerce.order.domain.OrderStatus;
import br.uniceub.ecommerce.order.exception.DownstreamUnavailableException;
import br.uniceub.ecommerce.order.exception.InvalidStatusTransitionException;
import br.uniceub.ecommerce.order.exception.OrderNotFoundException;
import br.uniceub.ecommerce.order.exception.ProductUnavailableException;
import br.uniceub.ecommerce.order.exception.StockUnavailableException;
import br.uniceub.ecommerce.order.repository.OrderRepository;
import br.uniceub.ecommerce.order.web.OrderRequest;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * Orquestracao do pedido (saga com compensacao). Nao e @Transactional de proposito: cada save e uma transacao curta
 * e nenhuma transacao de banco fica aberta durante chamadas HTTP a outros servicos.
 *
 * Fluxo de criacao: valida produtos -> grava PENDING -> reserva estoque -> CONFIRMED.
 * Se a reserva falha ou o resultado e incerto (timeout), o pedido vira FAILED e o estoque e liberado (compensacao).
 */
@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository repository;
    private final ProductClient productClient;
    private final InventoryClient inventoryClient;
    private final MeterRegistry meters;

    public OrderService(OrderRepository repository, ProductClient productClient, InventoryClient inventoryClient,
                        MeterRegistry meters) {
        this.repository = repository;
        this.productClient = productClient;
        this.inventoryClient = inventoryClient;
        this.meters = meters;
    }

    public List<Order> list(OrderStatus status) {
        return status == null ? repository.findAllByOrderByIdDesc() : repository.findByStatusOrderByIdDesc(status);
    }

    public Order get(Long id) {
        return repository.findById(id).orElseThrow(() -> new OrderNotFoundException(id));
    }

    public Order create(OrderRequest req) {
        // Junta linhas repetidas do mesmo produto.
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        req.items().forEach(i -> quantities.merge(i.productId(), i.quantity(), Integer::sum));

        Order order = new Order();
        order.setCustomerName(req.customerName().trim());
        order.setCustomerEmail(req.customerEmail().trim());
        for (Map.Entry<Long, Integer> e : quantities.entrySet()) {
            ProductInfo p = productClient.get(e.getKey());
            if (p == null || !p.active()) {
                throw new ProductUnavailableException("Produto " + e.getKey() + " nao esta disponivel para venda");
            }
            order.addItem(new OrderItem(p.id(), p.name(), p.sku(), p.price(), e.getValue()));
        }
        order.recalculateTotal();
        order.setStatus(OrderStatus.PENDING);
        Order saved = repository.save(order);

        List<ReservationItem> reservation = quantities.entrySet().stream()
                .map(e -> new ReservationItem(e.getKey(), e.getValue())).toList();
        try {
            inventoryClient.reserve(saved.getId(), reservation);
        } catch (StockUnavailableException e) {
            // O Inventory Service e atomico: nada foi reservado, nao precisa liberar.
            markFailed(saved, e.getMessage());
            throw e;
        } catch (DownstreamUnavailableException e) {
            // Resultado incerto (ex.: timeout depois de reservar): compensa por seguranca.
            compensate(saved.getId());
            markFailed(saved, e.getMessage());
            throw e;
        }

        try {
            saved.setStatus(OrderStatus.CONFIRMED);
            saved = repository.save(saved);
        } catch (RuntimeException e) {
            compensate(saved.getId());
            throw e;
        }
        count("CONFIRMED");
        return saved;
    }

    public Order updateStatus(Long id, OrderStatus target) {
        Order order = get(id);
        if (!target.isRequestable() || !order.getStatus().canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(order.getStatus(), target);
        }
        if (target == OrderStatus.CANCELLED && order.getStatus() == OrderStatus.CONFIRMED) {
            // Se nao conseguir devolver o estoque, o pedido NAO e cancelado (a excecao 503 sobe ao cliente).
            inventoryClient.release(order.getId());
        }
        order.setStatus(target);
        Order saved = repository.save(order);
        count(target.name());
        return saved;
    }

    private void markFailed(Order order, String reason) {
        order.setStatus(OrderStatus.FAILED);
        order.setFailureReason(reason != null && reason.length() > 500 ? reason.substring(0, 500) : reason);
        repository.save(order);
        count("FAILED");
    }

    /** Compensacao "melhor esforco": registra e segue, para nao mascarar o erro original. */
    private void compensate(Long orderId) {
        try {
            inventoryClient.release(orderId);
        } catch (RuntimeException ex) {
            log.error("Falha ao compensar (liberar estoque) do pedido {}: requer conciliacao manual", orderId, ex);
        }
    }

    private void count(String status) {
        meters.counter("orders.status.changes", "status", status).increment();
    }
}
