package br.uniceub.ecommerce.inventory.web;

import br.uniceub.ecommerce.inventory.domain.StockItem;
import java.time.Instant;

public record StockResponse(Long productId, String sku, int quantity, int minQuantity, boolean lowStock, Instant updatedAt) {
    public static StockResponse from(StockItem s) {
        return new StockResponse(s.getProductId(), s.getSku(), s.getQuantity(), s.getMinQuantity(), s.isLowStock(), s.getUpdatedAt());
    }
}
