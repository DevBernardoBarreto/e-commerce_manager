package br.uniceub.ecommerce.inventory.exception;

public class StockItemNotFoundException extends RuntimeException {
    public StockItemNotFoundException(Long productId) {
        super("Nao ha registro de estoque para o produto " + productId);
    }
}
