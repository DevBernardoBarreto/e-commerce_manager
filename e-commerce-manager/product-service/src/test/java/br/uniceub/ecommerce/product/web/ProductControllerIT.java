package br.uniceub.ecommerce.product.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Teste de integracao: sobe o contexto completo com H2 e exercita a API REST de ponta a ponta. */
@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerIT {

    @Autowired MockMvc mvc;

    private static final String BODY = """
            {"name":"Mouse Gamer","description":"RGB","price":99.90,"sku":"%s","active":true}
            """;

    @Test
    void createThenGetThenDelete() throws Exception {
        String location = mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.formatted("MOU-IT1")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sku").value("MOU-IT1"))
                .andReturn().getResponse().getHeader("Location");

        mvc.perform(get(location)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Mouse Gamer"));
        mvc.perform(delete(location)).andExpect(status().isNoContent());
        mvc.perform(get(location)).andExpect(status().isNotFound());
    }

    @Test
    void duplicateSkuReturns409() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(BODY.formatted("DUP-1")))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(BODY.formatted("DUP-1")))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidPayloadReturns400WithFieldErrors() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":-1,\"sku\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists())
                .andExpect(jsonPath("$.errors.price").exists());
    }
}
