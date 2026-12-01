package br.uniceub.ecommerce.inventory.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** Pedido de reserva (baixa atomica de varios itens) feito pelo Order Service. */
public record ReservationRequest(
        @NotNull(message = "O pedido e obrigatorio") Long orderId,
        @NotEmpty(message = "Informe ao menos um item") List<@Valid ReservationItem> items) {
}
