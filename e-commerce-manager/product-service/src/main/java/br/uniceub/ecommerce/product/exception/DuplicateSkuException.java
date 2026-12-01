package br.uniceub.ecommerce.product.exception;

public class DuplicateSkuException extends RuntimeException {
    public DuplicateSkuException(String sku) {
        super("Ja existe um produto com o SKU " + sku);
    }
}
