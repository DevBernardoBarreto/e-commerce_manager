package br.uniceub.ecommerce.order.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

/** Corpo de POST /api/orders. O preco vem sempre do Product Service, nunca do cliente. */
public record OrderRequest(
        @NotBlank(message = "O nome do cliente e obrigatorio") @Size(max = 150) String customerName,
        @NotBlank(message = "O e-mail e obrigatorio") @Email(message = "E-mail invalido") @Size(max = 150) String customerEmail,
        @NotEmpty(message = "Informe ao menos um item") List<@Valid OrderItemRequest> items) {
}
