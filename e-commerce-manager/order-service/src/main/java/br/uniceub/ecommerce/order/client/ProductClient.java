package br.uniceub.ecommerce.order.client;

import br.uniceub.ecommerce.order.exception.DownstreamUnavailableException;
import br.uniceub.ecommerce.order.exception.ProductUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Cliente REST do Product Service (consulta de preco, SKU e status do produto). */
@Component
public class ProductClient {

    private final RestClient rest;

    public ProductClient(RestClient.Builder builder, @Value("${services.product.url:http://localhost:8081}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(5000);
        this.rest = builder.baseUrl(baseUrl).requestFactory(factory).build();
    }

    public ProductInfo get(Long productId) {
        try {
            return rest.get().uri("/api/products/{id}", productId).retrieve().body(ProductInfo.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ProductUnavailableException("Produto " + productId + " nao encontrado");
        } catch (RestClientException e) {
            throw new DownstreamUnavailableException("product-service", e);
        }
    }
}
