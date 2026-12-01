package br.uniceub.ecommerce.order.exception;

public class OrderNotFoundException extends RuntimeException {
    public OrderNotFoundException(Long id) {
        super("Pedido " + id + " nao encontrado");
    }
}
