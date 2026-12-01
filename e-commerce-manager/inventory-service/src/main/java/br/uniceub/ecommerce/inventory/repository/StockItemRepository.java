package br.uniceub.ecommerce.inventory.repository;

import br.uniceub.ecommerce.inventory.domain.StockItem;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockItemRepository extends JpaRepository<StockItem, Long> {

    Optional<StockItem> findByProductId(Long productId);

    /** Bloqueio pessimista: serializa alteracoes concorrentes no mesmo saldo (evita estoque negativo). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from StockItem s where s.productId = :productId")
    Optional<StockItem> findByProductIdForUpdate(@Param("productId") Long productId);

    List<StockItem> findAllByOrderByProductIdAsc();

    @Query("select s from StockItem s where s.quantity <= s.minQuantity order by s.quantity asc, s.productId asc")
    List<StockItem> findLowStock();

    @Query("select count(s) from StockItem s where s.quantity <= s.minQuantity")
    long countLowStock();
}
