package br.uniceub.ecommerce.inventory.exception;

public class InsufficientStockException extends RuntimeException {
    public InsufficientStockException(Long productId, int available, int requested) {
        super("Estoque insuficiente para o produto " + productId + ": disponivel " + available + ", solicitado " + requested);
    }
}
