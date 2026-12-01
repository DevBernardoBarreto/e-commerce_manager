package br.uniceub.ecommerce.inventory.web;

import jakarta.validation.constraints.*;

public record MinQuantityRequest(
        @NotNull(message = "O estoque minimo e obrigatorio") @Min(value = 0, message = "O estoque minimo nao pode ser negativo") Integer minQuantity) {
}
