package br.uniceub.ecommerce.inventory.repository;

import br.uniceub.ecommerce.inventory.domain.MovementType;
import br.uniceub.ecommerce.inventory.domain.StockMovement;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    List<StockMovement> findByProductIdOrderByCreatedAtDescIdDesc(Long productId);
    List<StockMovement> findByReferenceAndType(String reference, MovementType type);
    boolean existsByReferenceAndType(String reference, MovementType type);
}
