
package com.nvs.ams;

import com.nvs.ams.config.SecurityConfig;
import com.nvs.ams.config.JwtUtil;
import com.nvs.ams.domain.models.User;
import com.nvs.ams.infra.repositories.UserRepository;
import com.nvs.ams.presentation.controller.HealthController;
import com.nvs.ams.presentation.controller.TicketController;
import com.nvs.ams.presentation.controller.UnitsController;
import com.nvs.ams.services.IncidentService;
import com.nvs.ams.services.OutbreakService;
import com.nvs.ams.services.TicketService;
import com.nvs.ams.services.UnitsService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        HealthController.class,
        TicketController.class,
        UnitsController.class
})
@Import(SecurityConfig.class)
class AmsApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TicketService ticketService;

    @MockitoBean
    private OutbreakService outbreakService;

    @MockitoBean
    private IncidentService incidentService;

    @MockitoBean
    private UnitsService unitsService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private JwtUtil jwtUtil;

    @Test
    void healthEndpointReturnsUp() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"ONLINE\"}"));
    }

    @Test
    void protectedEndpointWithoutTokenReturns401WithMessage() throws Exception {
        mockMvc.perform(get("/api/v1/tickets"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(
                        "{\"message\":\"Autenticação necessária.\"}"
                ));
    }

    @Test
    void unitsListIsPublic() throws Exception {
        mockMvc.perform(get("/api/v1/units"))
                .andExpect(status().isOk());
    }
}
