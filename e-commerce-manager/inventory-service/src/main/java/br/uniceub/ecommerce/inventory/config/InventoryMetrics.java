package br.uniceub.ecommerce.inventory.config;

import br.uniceub.ecommerce.inventory.repository.StockItemRepository;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Metrica de negocio para o Grafana: quantos produtos estao com estoque baixo. */
@Configuration
public class InventoryMetrics {

    @Bean
    Gauge lowStockGauge(MeterRegistry registry, StockItemRepository repository) {
        return Gauge.builder("inventory.low_stock.items", repository, StockItemRepository::countLowStock)
                .description("Produtos com estoque igual ou abaixo do minimo")
                .register(registry);
    }
}
