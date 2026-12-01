package br.uniceub.ecommerce.inventory.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Integracao ponta a ponta com H2. Cada teste usa ids de produto proprios porque o banco e compartilhado. */
@SpringBootTest
@AutoConfigureMockMvc
class InventoryControllerIT {

    @Autowired MockMvc mvc;

    private void send(String url, String json) throws Exception {
        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json)).andExpect(status().is2xxSuccessful());
    }

    @Test
    void entryThenExitUpdatesBalanceAndHistory() throws Exception {
        send("/api/inventory/9001/entries", "{\"quantity\":10,\"reason\":\"Compra\",\"sku\":\"it-1\"}");

        mvc.perform(post("/api/inventory/9001/exits").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"quantity\":4,\"reason\":\"Venda\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantity").value(6))
                .andExpect(jsonPath("$.sku").value("IT-1"));

        mvc.perform(get("/api/inventory/9001/movements"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("EXIT"))
                .andExpect(jsonPath("$[1].type").value("ENTRY"));
    }

    @Test
    void exitBeyondBalanceReturns409AndKeepsBalance() throws Exception {
        send("/api/inventory/9002/entries", "{\"quantity\":2}");

        mvc.perform(post("/api/inventory/9002/exits").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":3}"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/inventory/9002")).andExpect(jsonPath("$.quantity").value(2));
    }

    @Test
    void unknownProductReturns404() throws Exception {
        mvc.perform(get("/api/inventory/987654")).andExpect(status().isNotFound());
    }

    @Test
    void invalidQuantityReturns400() throws Exception {
        mvc.perform(post("/api/inventory/9003/entries").contentType(MediaType.APPLICATION_JSON).content("{\"quantity\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.quantity").exists());
    }

    @Test
    void lowStockEndpointListsItemsAtOrBelowMinimum() throws Exception {
        send("/api/inventory/9004/entries", "{\"quantity\":2}");

        mvc.perform(get("/api/inventory/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.productId==9004)]").isNotEmpty());

        mvc.perform(put("/api/inventory/9004/min-quantity").contentType(MediaType.APPLICATION_JSON).content("{\"minQuantity\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lowStock").value(false));
    }

    @Test
    void reservationIsAllOrNothing() throws Exception {
        send("/api/inventory/9101/entries", "{\"quantity\":5}");
        send("/api/inventory/9102/entries", "{\"quantity\":1}");

        mvc.perform(post("/api/inventory/reservations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderId\":9100,\"items\":[{\"productId\":9101,\"quantity\":2},{\"productId\":9102,\"quantity\":2}]}"))
                .andExpect(status().isConflict());

        mvc.perform(get("/api/inventory/9101")).andExpect(jsonPath("$.quantity").value(5));
        mvc.perform(get("/api/inventory/9102")).andExpect(jsonPath("$.quantity").value(1));
    }

    @Test
    void reserveThenReleaseRestoresStockAndIsIdempotent() throws Exception {
        send("/api/inventory/9201/entries", "{\"quantity\":10}");
        String body = "{\"orderId\":9200,\"items\":[{\"productId\":9201,\"quantity\":4}]}";

        send("/api/inventory/reservations", body);
        send("/api/inventory/reservations", body); // repetido: nao baixa de novo
        mvc.perform(get("/api/inventory/9201")).andExpect(jsonPath("$.quantity").value(6));

        mvc.perform(post("/api/inventory/reservations/9200/release")).andExpect(status().isNoContent());
        mvc.perform(post("/api/inventory/reservations/9200/release")).andExpect(status().isNoContent());
        mvc.perform(get("/api/inventory/9201")).andExpect(jsonPath("$.quantity").value(10));
    }
}
