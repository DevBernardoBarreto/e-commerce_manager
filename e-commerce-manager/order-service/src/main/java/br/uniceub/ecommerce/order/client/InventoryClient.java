package br.uniceub.ecommerce.order.client;

import br.uniceub.ecommerce.order.exception.DownstreamUnavailableException;
import br.uniceub.ecommerce.order.exception.StockUnavailableException;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** Cliente REST do Inventory Service (reserva de estoque e compensacao). */
@Component
public class InventoryClient {

    private final RestClient rest;

    public InventoryClient(RestClient.Builder builder, @Value("${services.inventory.url:http://localhost:8082}") String baseUrl) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(5000);
        this.rest = builder.baseUrl(baseUrl).requestFactory(factory).build();
    }

    /** Reserva atomica. 409 vira StockUnavailableException; falhas de rede/5xx viram DownstreamUnavailableException. */
    public void reserve(Long orderId, List<ReservationItem> items) {
        try {
            rest.post().uri("/api/inventory/reservations")
                    .body(new ReservationRequest(orderId, items))
                    .retrieve().toBodilessEntity();
        } catch (HttpClientErrorException.Conflict e) {
            throw new StockUnavailableException(extractDetail(e));
        } catch (RestClientException e) {
            throw new DownstreamUnavailableException("inventory-service", e);
        }
    }

    /** Compensacao: devolve o estoque reservado (idempotente no Inventory Service). */
    public void release(Long orderId) {
        try {
            rest.post().uri("/api/inventory/reservations/{orderId}/release", orderId).retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            throw new DownstreamUnavailableException("inventory-service", e);
        }
    }

    private String extractDetail(HttpClientErrorException e) {
        try {
            Map<?, ?> body = e.getResponseBodyAs(Map.class);
            Object detail = body == null ? null : body.get("detail");
            return detail != null ? String.valueOf(detail) : "Estoque insuficiente";
        } catch (RuntimeException ex) {
            return "Estoque insuficiente";
        }
    }
}
