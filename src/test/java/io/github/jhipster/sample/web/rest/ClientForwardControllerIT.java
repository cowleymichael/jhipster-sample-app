package io.github.jhipster.sample.web.rest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.handler;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.jhipster.sample.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@IntegrationTest
@AutoConfigureMockMvc
class ClientForwardControllerIT {

    @Autowired
    private MockMvc restMockMvc;

    @Test
    void applicationForwardsNestedClientDirectory() throws Exception {
        restMockMvc
            .perform(get("/operation/42/view/"))
            .andExpect(status().isOk())
            .andExpect(handler().handlerType(ClientForwardController.class))
            .andExpect(forwardedUrl("/"));
    }
}
