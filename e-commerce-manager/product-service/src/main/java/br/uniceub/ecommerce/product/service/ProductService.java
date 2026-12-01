package br.uniceub.ecommerce.product.service;

import br.uniceub.ecommerce.product.domain.Product;
import br.uniceub.ecommerce.product.exception.DuplicateSkuException;
import br.uniceub.ecommerce.product.exception.ProductNotFoundException;
import br.uniceub.ecommerce.product.repository.ProductRepository;
import br.uniceub.ecommerce.product.web.ProductRequest;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Regras de negocio do catalogo: SKU unico, ativacao/desativacao e CRUD. */
@Service
public class ProductService {

    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public List<Product> list(String search) {
        if (search == null || search.isBlank()) {
            return repository.findAll().stream()
                    .sorted(Comparator.comparing(Product::getName, String.CASE_INSENSITIVE_ORDER)).toList();
        }
        return repository.findByNameContainingIgnoreCaseOrderByNameAsc(search.trim());
    }

    @Transactional(readOnly = true)
    public Product get(Long id) {
        return repository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Transactional
    public Product create(ProductRequest req) {
        String sku = req.sku().trim().toUpperCase();
        if (repository.existsBySku(sku)) {
            throw new DuplicateSkuException(sku);
        }
        Product p = new Product();
        apply(p, req, sku);
        return repository.save(p);
    }

    @Transactional
    public Product update(Long id, ProductRequest req) {
        Product p = get(id);
        String sku = req.sku().trim().toUpperCase();
        if (repository.existsBySkuAndIdNot(sku, id)) {
            throw new DuplicateSkuException(sku);
        }
        apply(p, req, sku);
        return repository.save(p);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(get(id));
    }

    private void apply(Product p, ProductRequest req, String sku) {
        p.setName(req.name().trim());
        p.setDescription(req.description());
        p.setPrice(req.price());
        p.setSku(sku);
        p.setActive(req.active() == null || req.active());
    }
}
