package br.uniceub.ecommerce.order.domain;

import java.util.Set;

/**
 * Ciclo de vida do pedido:
 * PENDING -> CONFIRMED (estoque reservado) -> SHIPPED -> DELIVERED;
 * PENDING/CONFIRMED -> CANCELLED (estoque devolvido); PENDING -> FAILED (reserva falhou).
 */
public enum OrderStatus {
    PENDING, CONFIRMED, SHIPPED, DELIVERED, CANCELLED, FAILED;

    public Set<OrderStatus> next() {
        return switch (this) {
            case PENDING -> Set.of(CONFIRMED, FAILED, CANCELLED);
            case CONFIRMED -> Set.of(SHIPPED, CANCELLED);
            case SHIPPED -> Set.of(DELIVERED);
            case DELIVERED, CANCELLED, FAILED -> Set.of();
        };
    }

    public boolean canTransitionTo(OrderStatus target) {
        return next().contains(target);
    }

    /** Status que o cliente da API pode solicitar; os demais sao controlados pelo proprio servico. */
    public boolean isRequestable() {
        return this == SHIPPED || this == DELIVERED || this == CANCELLED;
    }
}
