package br.uniceub.ecommerce.order.client;

import java.util.List;

public record ReservationRequest(Long orderId, List<ReservationItem> items) {
}
