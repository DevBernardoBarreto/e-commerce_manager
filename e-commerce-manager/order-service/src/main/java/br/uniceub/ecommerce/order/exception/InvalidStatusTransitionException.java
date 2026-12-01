package br.uniceub.ecommerce.order.exception;

import br.uniceub.ecommerce.order.domain.OrderStatus;

public class InvalidStatusTransitionException extends RuntimeException {
    public InvalidStatusTransitionException(OrderStatus from, OrderStatus to) {
        super("Transicao de status invalida: " + from + " -> " + to);
    }
}
