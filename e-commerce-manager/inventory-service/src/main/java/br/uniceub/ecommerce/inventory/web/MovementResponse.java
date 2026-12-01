package br.uniceub.ecommerce.inventory.web;

import br.uniceub.ecommerce.inventory.domain.MovementType;
import br.uniceub.ecommerce.inventory.domain.StockMovement;
import java.time.Instant;

public record MovementResponse(Long id, Long productId, MovementType type, int quantity, int balanceAfter,
                               String reason, String reference, Instant createdAt) {
    public static MovementResponse from(StockMovement m) {
        return new MovementResponse(m.getId(), m.getProductId(), m.getType(), m.getQuantity(), m.getBalanceAfter(),
                m.getReason(), m.getReference(), m.getCreatedAt());
    }
}
