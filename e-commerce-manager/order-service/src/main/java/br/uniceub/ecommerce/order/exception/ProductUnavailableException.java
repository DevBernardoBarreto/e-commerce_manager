package br.uniceub.ecommerce.order.exception;

/** Produto inexistente ou inativo: o pedido nao pode ser criado. */
public class ProductUnavailableException extends RuntimeException {
    public ProductUnavailableException(String message) {
        super(message);
    }
}
