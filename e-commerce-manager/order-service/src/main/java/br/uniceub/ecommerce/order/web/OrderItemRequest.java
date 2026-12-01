package br.uniceub.ecommerce.order.web;

import jakarta.validation.constraints.*;

public record OrderItemRequest(
        @NotNull(message = "O produto e obrigatorio") Long productId,
        @NotNull(message = "A quantidade e obrigatoria") @Min(value = 1, message = "A quantidade deve ser no minimo 1") Integer quantity) {
}
