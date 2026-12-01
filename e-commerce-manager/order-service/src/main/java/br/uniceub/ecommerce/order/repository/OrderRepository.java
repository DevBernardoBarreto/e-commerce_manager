package br.uniceub.ecommerce.order.repository;

import br.uniceub.ecommerce.order.domain.Order;
import br.uniceub.ecommerce.order.domain.OrderStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findAllByOrderByIdDesc();
    List<Order> findByStatusOrderByIdDesc(OrderStatus status);
    long countByStatus(OrderStatus status);
}
