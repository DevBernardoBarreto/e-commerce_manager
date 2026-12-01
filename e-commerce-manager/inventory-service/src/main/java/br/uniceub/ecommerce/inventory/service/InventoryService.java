package br.uniceub.ecommerce.inventory.service;

import br.uniceub.ecommerce.inventory.domain.MovementType;
import br.uniceub.ecommerce.inventory.domain.StockItem;
import br.uniceub.ecommerce.inventory.domain.StockMovement;
import br.uniceub.ecommerce.inventory.exception.InsufficientStockException;
import br.uniceub.ecommerce.inventory.exception.StockItemNotFoundException;
import br.uniceub.ecommerce.inventory.repository.StockItemRepository;
import br.uniceub.ecommerce.inventory.repository.StockMovementRepository;
import br.uniceub.ecommerce.inventory.web.ReservationItem;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Regras de estoque: entradas/saidas com historico, bloqueio de saldo negativo, alerta de estoque baixo
 * e reserva/liberacao atomicas e idempotentes para o Order Service (padrao de compensacao).
 */
@Service
public class InventoryService {

    private final StockItemRepository stockItems;
    private final StockMovementRepository movements;

    public InventoryService(StockItemRepository stockItems, StockMovementRepository movements) {
        this.stockItems = stockItems;
        this.movements = movements;
    }

    public static String referenceFor(Long orderId) {
        return "ORDER-" + orderId;
    }

    @Transactional(readOnly = true)
    public List<StockItem> list() {
        return stockItems.findAllByOrderByProductIdAsc();
    }

    @Transactional(readOnly = true)
    public List<StockItem> lowStock() {
        return stockItems.findLowStock();
    }

    @Transactional(readOnly = true)
    public StockItem get(Long productId) {
        return stockItems.findByProductId(productId).orElseThrow(() -> new StockItemNotFoundException(productId));
    }

    @Transactional(readOnly = true)
    public List<StockMovement> history(Long productId) {
        get(productId);
        return movements.findByProductIdOrderByCreatedAtDescIdDesc(productId);
    }

    /** Entrada de estoque. Cria o registro de estoque do produto se ainda nao existir. */
    @Transactional
    public StockItem registerEntry(Long productId, int quantity, String reason, String sku) {
        StockItem item = stockItems.findByProductIdForUpdate(productId).orElseGet(() -> {
            StockItem created = new StockItem();
            created.setProductId(productId);
            created.setQuantity(0);
            return created;
        });
        if ((item.getSku() == null || item.getSku().isBlank()) && sku != null && !sku.isBlank()) {
            item.setSku(sku.trim().toUpperCase());
        }
        item.increase(quantity);
        item = stockItems.save(item);
        record(item, MovementType.ENTRY, quantity, reason, null);
        return item;
    }

    /** Saida de estoque. Falha com 409 se o saldo ficaria negativo. */
    @Transactional
    public StockItem registerExit(Long productId, int quantity, String reason) {
        StockItem item = stockItems.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new StockItemNotFoundException(productId));
        item.decrease(quantity);
        item = stockItems.save(item);
        record(item, MovementType.EXIT, quantity, reason, null);
        return item;
    }

    @Transactional
    public StockItem updateMinQuantity(Long productId, int minQuantity) {
        StockItem item = stockItems.findByProductIdForUpdate(productId)
                .orElseThrow(() -> new StockItemNotFoundException(productId));
        item.setMinQuantity(minQuantity);
        return stockItems.save(item);
    }

    /**
     * Reserva todos os itens de um pedido ou nenhum: se um item nao tem saldo, a excecao desfaz a transacao inteira.
     * Idempotente: repetir a chamada para o mesmo pedido nao baixa o estoque duas vezes.
     */
    @Transactional
    public void reserve(Long orderId, List<ReservationItem> items) {
        String reference = referenceFor(orderId);
        if (movements.existsByReferenceAndType(reference, MovementType.RESERVATION)) {
            return;
        }
        // Ordem fixa por produto evita deadlock entre reservas concorrentes.
        Map<Long, Integer> totals = new TreeMap<>();
        for (ReservationItem i : items) {
            totals.merge(i.productId(), i.quantity(), Integer::sum);
        }
        for (Map.Entry<Long, Integer> e : totals.entrySet()) {
            StockItem item = stockItems.findByProductIdForUpdate(e.getKey())
                    .orElseThrow(() -> new InsufficientStockException(e.getKey(), 0, e.getValue()));
            item.decrease(e.getValue());
            item = stockItems.save(item);
            record(item, MovementType.RESERVATION, e.getValue(), "Reserva do pedido " + orderId, reference);
        }
    }

    /** Compensacao: devolve ao estoque o que foi reservado para o pedido. Idempotente e segura se nada foi reservado. */
    @Transactional
    public void release(Long orderId) {
        String reference = referenceFor(orderId);
        if (movements.existsByReferenceAndType(reference, MovementType.RELEASE)) {
            return;
        }
        List<StockMovement> reservations = movements.findByReferenceAndType(reference, MovementType.RESERVATION).stream()
                .sorted(Comparator.comparing(StockMovement::getProductId)).toList();
        for (StockMovement m : reservations) {
            StockItem item = stockItems.findByProductIdForUpdate(m.getProductId())
                    .orElseThrow(() -> new StockItemNotFoundException(m.getProductId()));
            item.increase(m.getQuantity());
            item = stockItems.save(item);
            record(item, MovementType.RELEASE, m.getQuantity(), "Liberacao do pedido " + orderId, reference);
        }
    }

    private void record(StockItem item, MovementType type, int quantity, String reason, String reference) {
        movements.save(new StockMovement(item.getProductId(), type, quantity, item.getQuantity(), reason, reference));
    }
}
