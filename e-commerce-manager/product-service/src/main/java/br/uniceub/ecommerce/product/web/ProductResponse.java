package br.uniceub.ecommerce.product.web;

import br.uniceub.ecommerce.product.domain.Product;
import java.math.BigDecimal;
import java.time.Instant;

public record ProductResponse(Long id, String name, String description, BigDecimal price, String sku,
                              boolean active, Instant createdAt, Instant updatedAt) {
    public static ProductResponse from(Product p) {
        return new ProductResponse(p.getId(), p.getName(), p.getDescription(), p.getPrice(), p.getSku(),
                p.isActive(), p.getCreatedAt(), p.getUpdatedAt());
    }
}
