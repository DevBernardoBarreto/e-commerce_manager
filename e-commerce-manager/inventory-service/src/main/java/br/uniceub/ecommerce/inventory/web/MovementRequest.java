package br.uniceub.ecommerce.inventory.web;

import jakarta.validation.constraints.*;

/** Corpo de entrada/saida manual de estoque. O SKU so e usado ao criar o registro de estoque. */
public record MovementRequest(
        @NotNull(message = "A quantidade e obrigatoria") @Min(value = 1, message = "A quantidade deve ser no minimo 1") Integer quantity,
        @Size(max = 255) String reason,
        @Size(max = 50) String sku) {
}
