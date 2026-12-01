package br.uniceub.ecommerce.order.web;

import br.uniceub.ecommerce.order.domain.Order;
import br.uniceub.ecommerce.order.domain.OrderItem;
import br.uniceub.ecommerce.order.domain.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(Long id, String customerName, String customerEmail, OrderStatus status, BigDecimal total,
                            String failureReason, List<Item> items, Instant createdAt, Instant updatedAt) {

    public record Item(Long productId, String productName, String sku, BigDecimal unitPrice, int quantity, BigDecimal subtotal) {
        static Item from(OrderItem i) {
            return new Item(i.getProductId(), i.getProductName(), i.getSku(), i.getUnitPrice(), i.getQuantity(), i.getSubtotal());
        }
    }

    public static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getCustomerName(), o.getCustomerEmail(), o.getStatus(), o.getTotal(),
                o.getFailureReason(), o.getItems().stream().map(Item::from).toList(), o.getCreatedAt(), o.getUpdatedAt());
    }
}
