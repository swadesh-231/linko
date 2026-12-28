package com.security;

import com.integration.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.head;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityConfigTest extends IntegrationTest {

    @Test
    void anyoneCanCheckThatTheApplicationIsAlive() throws Exception {
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(head("/actuator/health/liveness"))
                .andExpect(status().isOk());
    }

    @Test
    void anyoneCanCallTheHealthRoute() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mockMvc.perform(head("/health"))
                .andExpect(status().isOk());
    }

    @Test
    void theHealthPathIsOpenOnlyForReading() throws Exception {
        mockMvc.perform(delete("/health")).andExpect(status().isUnauthorized());
    }

    @Test
    void theOtherActuatorEndpointsStillNeedAToken() throws Exception {
        mockMvc.perform(get("/actuator/health")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/health/readiness")).andExpect(status().isUnauthorized());
    }
}
