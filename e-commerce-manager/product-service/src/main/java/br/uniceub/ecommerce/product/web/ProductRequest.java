package br.uniceub.ecommerce.product.web;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

/** Corpo aceito em POST/PUT. As anotacoes de validacao geram HTTP 400 automaticamente. */
public record ProductRequest(
        @NotBlank(message = "O nome e obrigatorio") @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @NotNull(message = "O preco e obrigatorio") @DecimalMin(value = "0.01", message = "O preco deve ser maior que zero")
        @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotBlank(message = "O SKU e obrigatorio") @Size(max = 50) String sku,
        Boolean active) {
}
