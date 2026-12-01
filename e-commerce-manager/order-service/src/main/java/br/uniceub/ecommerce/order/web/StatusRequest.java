package br.uniceub.ecommerce.order.web;

import br.uniceub.ecommerce.order.domain.OrderStatus;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull(message = "O status e obrigatorio") OrderStatus status) {
}
