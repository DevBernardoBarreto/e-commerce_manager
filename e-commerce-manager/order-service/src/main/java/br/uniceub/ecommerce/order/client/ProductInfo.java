package br.uniceub.ecommerce.order.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

/** Visao minima do produto retornada pelo Product Service. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ProductInfo(Long id, String name, String sku, BigDecimal price, boolean active) {
}
