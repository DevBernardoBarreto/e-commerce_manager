package br.uniceub.ecommerce.order.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.uniceub.ecommerce.order.client.InventoryClient;
import br.uniceub.ecommerce.order.client.ProductClient;
import br.uniceub.ecommerce.order.client.ProductInfo;
import br.uniceub.ecommerce.order.exception.StockUnavailableException;
import java.math.BigDecimal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Integracao com H2; os outros microsservicos sao simulados por mocks. */
@SpringBootTest
@AutoConfigureMockMvc
class OrderControllerIT {

    @Autowired MockMvc mvc;
    @MockitoBean ProductClient productClient;
    @MockitoBean InventoryClient inventoryClient;

    private static final String BODY = """
            {"customerName":"Maria","customerEmail":"maria@email.com","items":[{"productId":1,"quantity":%d}]}
            """;

    @BeforeEach
    void stubProduct() {
        when(productClient.get(1L)).thenReturn(new ProductInfo(1L, "Camiseta", "CAM-001", new BigDecimal("49.90"), true));
    }

    @Test
    void createsConfirmedOrderThenShipsAndDelivers() throws Exception {
        String location = mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(BODY.formatted(2)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.total").value(99.80))
                .andExpect(jsonPath("$.items[0].sku").value("CAM-001"))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(patch(location + "/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"SHIPPED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("SHIPPED"));
        mvc.perform(patch(location + "/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"DELIVERED\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DELIVERED"));
        mvc.perform(patch(location + "/status").contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void insufficientStockReturns409AndLeavesFailedOrder() throws Exception {
        doThrow(new StockUnavailableException("Estoque insuficiente para o produto 1")).when(inventoryClient).reserve(anyLong(), any());

        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON).content(BODY.formatted(500)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Estoque insuficiente para o produto 1"));

        mvc.perform(get("/api/orders").param("status", "FAILED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].failureReason").value("Estoque insuficiente para o produto 1"));
    }

    @Test
    void invalidPayloadReturns400() throws Exception {
        mvc.perform(post("/api/orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerName\":\"\",\"customerEmail\":\"x\",\"items\":[]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.customerName").exists())
                .andExpect(jsonPath("$.errors.customerEmail").exists())
                .andExpect(jsonPath("$.errors.items").exists());
    }

    @Test
    void unknownOrderReturns404() throws Exception {
        mvc.perform(get("/api/orders/987654")).andExpect(status().isNotFound());
    }
}
