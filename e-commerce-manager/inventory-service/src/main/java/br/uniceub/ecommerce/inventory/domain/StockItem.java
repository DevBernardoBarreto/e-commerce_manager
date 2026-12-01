package br.uniceub.ecommerce.inventory.domain;

import br.uniceub.ecommerce.inventory.exception.InsufficientStockException;
import jakarta.persistence.*;
import java.time.Instant;

/** Saldo de estoque de um produto. O produto e identificado pelo id do Product Service (sem FK entre bancos). */
@Entity
@Table(name = "stock_items", uniqueConstraints = @UniqueConstraint(name = "uk_stock_product", columnNames = "product_id"))
public class StockItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "product_id", nullable = false)
    private Long productId;

    @Column(length = 50)
    private String sku;

    @Column(nullable = false)
    private int quantity;

    /** Limite para o alerta de estoque baixo: quantity <= minQuantity. */
    @Column(name = "min_quantity", nullable = false)
    private int minQuantity = 5;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    @PreUpdate
    void touch() {
        updatedAt = Instant.now();
    }

    public void increase(int amount) {
        quantity += amount;
    }

    /** Remove unidades; nunca permite saldo negativo. */
    public void decrease(int amount) {
        if (amount > quantity) {
            throw new InsufficientStockException(productId, quantity, amount);
        }
        quantity -= amount;
    }

    public boolean isLowStock() {
        return quantity <= minQuantity;
    }

    public Long getId() { return id; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }
    public int getMinQuantity() { return minQuantity; }
    public void setMinQuantity(int minQuantity) { this.minQuantity = minQuantity; }
    public Instant getUpdatedAt() { return updatedAt; }
}
