package br.uniceub.ecommerce.order.exception;

/** O Inventory Service recusou a reserva (HTTP 409): estoque insuficiente. */
public class StockUnavailableException extends RuntimeException {
    public StockUnavailableException(String message) {
        super(message);
    }
}
