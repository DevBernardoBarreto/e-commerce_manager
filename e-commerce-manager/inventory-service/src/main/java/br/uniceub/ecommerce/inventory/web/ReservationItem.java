package br.uniceub.ecommerce.inventory.web;

import jakarta.validation.constraints.*;

public record ReservationItem(
        @NotNull(message = "O produto e obrigatorio") Long productId,
        @NotNull @Min(value = 1, message = "A quantidade deve ser no minimo 1") Integer quantity) {
}
