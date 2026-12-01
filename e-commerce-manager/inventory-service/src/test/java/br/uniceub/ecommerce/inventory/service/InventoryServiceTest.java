package br.uniceub.ecommerce.inventory.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import br.uniceub.ecommerce.inventory.domain.MovementType;
import br.uniceub.ecommerce.inventory.domain.StockItem;
import br.uniceub.ecommerce.inventory.domain.StockMovement;
import br.uniceub.ecommerce.inventory.exception.InsufficientStockException;
import br.uniceub.ecommerce.inventory.exception.StockItemNotFoundException;
import br.uniceub.ecommerce.inventory.repository.StockItemRepository;
import br.uniceub.ecommerce.inventory.repository.StockMovementRepository;
import br.uniceub.ecommerce.inventory.web.ReservationItem;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class InventoryServiceTest {

    @Mock StockItemRepository stockItems;
    @Mock StockMovementRepository movements;
    @InjectMocks InventoryService service;

    private StockItem item(long productId, int qty) {
        StockItem s = new StockItem();
        s.setProductId(productId);
        s.setQuantity(qty);
        return s;
    }

    @Test
    void entryCreatesStockItemWhenMissingAndRecordsMovement() {
        when(stockItems.findByProductIdForUpdate(10L)).thenReturn(Optional.empty());
        when(stockItems.save(any(StockItem.class))).thenAnswer(i -> i.getArgument(0));

        StockItem result = service.registerEntry(10L, 7, "Compra", " abc-1 ");

        assertThat(result.getQuantity()).isEqualTo(7);
        assertThat(result.getSku()).isEqualTo("ABC-1");
        ArgumentCaptor<StockMovement> cap = ArgumentCaptor.forClass(StockMovement.class);
        verify(movements).save(cap.capture());
        assertThat(cap.getValue().getType()).isEqualTo(MovementType.ENTRY);
        assertThat(cap.getValue().getBalanceAfter()).isEqualTo(7);
    }

    @Test
    void exitBlocksNegativeStock() {
        when(stockItems.findByProductIdForUpdate(10L)).thenReturn(Optional.of(item(10, 3)));

        assertThatThrownBy(() -> service.registerExit(10L, 4, "Perda")).isInstanceOf(InsufficientStockException.class);

        verify(stockItems, never()).save(any());
        verify(movements, never()).save(any());
    }

    @Test
    void exitDecreasesQuantityAndRecordsMovement() {
        when(stockItems.findByProductIdForUpdate(10L)).thenReturn(Optional.of(item(10, 5)));
        when(stockItems.save(any(StockItem.class))).thenAnswer(i -> i.getArgument(0));

        StockItem result = service.registerExit(10L, 5, "Venda");

        assertThat(result.getQuantity()).isZero();
        verify(movements).save(any(StockMovement.class));
    }

    @Test
    void exitOfUnknownProductThrowsNotFound() {
        when(stockItems.findByProductIdForUpdate(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.registerExit(99L, 1, null)).isInstanceOf(StockItemNotFoundException.class);
    }

    @Test
    void lowStockFlagUsesMinQuantity() {
        StockItem s = item(1, 5);
        s.setMinQuantity(5);
        assertThat(s.isLowStock()).isTrue();
        s.increase(1);
        assertThat(s.isLowStock()).isFalse();
    }

    @Test
    void reserveDecreasesEveryItemAndMergesDuplicates() {
        StockItem a = item(1, 10);
        StockItem b = item(2, 10);
        when(movements.existsByReferenceAndType("ORDER-5", MovementType.RESERVATION)).thenReturn(false);
        when(stockItems.findByProductIdForUpdate(1L)).thenReturn(Optional.of(a));
        when(stockItems.findByProductIdForUpdate(2L)).thenReturn(Optional.of(b));
        when(stockItems.save(any(StockItem.class))).thenAnswer(i -> i.getArgument(0));

        service.reserve(5L, List.of(new ReservationItem(1L, 2), new ReservationItem(2L, 3), new ReservationItem(1L, 1)));

        assertThat(a.getQuantity()).isEqualTo(7);
        assertThat(b.getQuantity()).isEqualTo(7);
        verify(movements, times(2)).save(any(StockMovement.class));
    }

    @Test
    void reserveFailsWhenAnyItemLacksStock() {
        when(movements.existsByReferenceAndType("ORDER-5", MovementType.RESERVATION)).thenReturn(false);
        when(stockItems.findByProductIdForUpdate(1L)).thenReturn(Optional.of(item(1, 1)));

        assertThatThrownBy(() -> service.reserve(5L, List.of(new ReservationItem(1L, 2))))
                .isInstanceOf(InsufficientStockException.class);
        verify(movements, never()).save(any());
    }

    @Test
    void reserveFailsWhenProductHasNoStockRecord() {
        when(movements.existsByReferenceAndType("ORDER-5", MovementType.RESERVATION)).thenReturn(false);
        when(stockItems.findByProductIdForUpdate(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reserve(5L, List.of(new ReservationItem(1L, 2))))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void reserveIsIdempotent() {
        when(movements.existsByReferenceAndType("ORDER-5", MovementType.RESERVATION)).thenReturn(true);

        service.reserve(5L, List.of(new ReservationItem(1L, 2)));

        verifyNoInteractions(stockItems);
    }

    @Test
    void releaseRestoresReservedQuantity() {
        StockItem a = item(1, 7);
        StockMovement reservation = new StockMovement(1L, MovementType.RESERVATION, 3, 7, "x", "ORDER-5");
        when(movements.existsByReferenceAndType("ORDER-5", MovementType.RELEASE)).thenReturn(false);
        when(movements.findByReferenceAndType("ORDER-5", MovementType.RESERVATION)).thenReturn(List.of(reservation));
        when(stockItems.findByProductIdForUpdate(1L)).thenReturn(Optional.of(a));
        when(stockItems.save(any(StockItem.class))).thenAnswer(i -> i.getArgument(0));

        service.release(5L);

        assertThat(a.getQuantity()).isEqualTo(10);
        verify(movements).save(any(StockMovement.class));
    }

    @Test
    void releaseIsIdempotent() {
        when(movements.existsByReferenceAndType("ORDER-5", MovementType.RELEASE)).thenReturn(true);
        service.release(5L);
        verifyNoInteractions(stockItems);
    }

    @Test
    void releaseWithoutReservationDoesNothing() {
        when(movements.existsByReferenceAndType("ORDER-5", MovementType.RELEASE)).thenReturn(false);
        when(movements.findByReferenceAndType("ORDER-5", MovementType.RESERVATION)).thenReturn(List.of());
        service.release(5L);
        verifyNoInteractions(stockItems);
    }
}
