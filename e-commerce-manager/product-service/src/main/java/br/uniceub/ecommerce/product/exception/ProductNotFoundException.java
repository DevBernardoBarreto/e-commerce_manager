package br.uniceub.ecommerce.product.exception;

public class ProductNotFoundException extends RuntimeException {
    public ProductNotFoundException(Long id) {
        super("Produto " + id + " nao encontrado");
    }
}
