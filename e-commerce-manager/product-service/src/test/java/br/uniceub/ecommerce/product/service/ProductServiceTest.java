package br.uniceub.ecommerce.product.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import br.uniceub.ecommerce.product.domain.Product;
import br.uniceub.ecommerce.product.exception.DuplicateSkuException;
import br.uniceub.ecommerce.product.exception.ProductNotFoundException;
import br.uniceub.ecommerce.product.repository.ProductRepository;
import br.uniceub.ecommerce.product.web.ProductRequest;
import java.math.BigDecimal;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock ProductRepository repository;
    @InjectMocks ProductService service;

    private ProductRequest req(String sku) {
        return new ProductRequest("Teclado", "Mecanico", new BigDecimal("199.90"), sku, true);
    }

    @Test
    void createNormalizesSkuAndSaves() {
        when(repository.existsBySku("TEC-1")).thenReturn(false);
        when(repository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        Product p = service.create(req(" tec-1 "));

        assertThat(p.getSku()).isEqualTo("TEC-1");
        assertThat(p.isActive()).isTrue();
        verify(repository).save(any(Product.class));
    }

    @Test
    void createRejectsDuplicateSku() {
        when(repository.existsBySku("TEC-1")).thenReturn(true);
        assertThatThrownBy(() -> service.create(req("TEC-1"))).isInstanceOf(DuplicateSkuException.class);
        verify(repository, never()).save(any());
    }

    @Test
    void getThrowsWhenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.get(99L)).isInstanceOf(ProductNotFoundException.class);
    }

    @Test
    void updateChangesFields() {
        Product existing = new Product();
        existing.setSku("OLD");
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.existsBySkuAndIdNot("TEC-2", 1L)).thenReturn(false);
        when(repository.save(any(Product.class))).thenAnswer(i -> i.getArgument(0));

        Product p = service.update(1L, req("TEC-2"));

        assertThat(p.getSku()).isEqualTo("TEC-2");
        assertThat(p.getPrice()).isEqualByComparingTo("199.90");
    }

    @Test
    void updateRejectsSkuOwnedByAnotherProduct() {
        when(repository.findById(1L)).thenReturn(Optional.of(new Product()));
        when(repository.existsBySkuAndIdNot("TEC-2", 1L)).thenReturn(true);
        assertThatThrownBy(() -> service.update(1L, req("TEC-2"))).isInstanceOf(DuplicateSkuException.class);
    }

    @Test
    void deleteRemovesExistingProduct() {
        Product p = new Product();
        when(repository.findById(1L)).thenReturn(Optional.of(p));
        service.delete(1L);
        verify(repository).delete(p);
    }
}
