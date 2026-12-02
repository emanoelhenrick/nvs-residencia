package com.nvs.ams;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import com.nvs.ams.config.SecurityConfig;
import com.nvs.ams.config.JwtUtil;
import com.nvs.ams.services.AccessLogService;
import com.nvs.ams.services.AuthService;
import com.nvs.ams.services.IncidentService;
import com.nvs.ams.services.NotificationService;
import com.nvs.ams.services.SlaReportingService;
import com.nvs.ams.services.TicketService;
import com.nvs.ams.services.UnitsService;
import com.nvs.ams.services.UserAdminService;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.nvs.ams.infra.repositories.UserRepository;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest
@Import(SecurityConfig.class)
class AmsApplicationTests {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private TicketService ticketService;

	@MockitoBean
	private IncidentService incidentService;

	@MockitoBean
	private UnitsService unitsService;

	@MockitoBean
	private UserAdminService userAdminService;

	@MockitoBean
	private AuthService authService;

	@MockitoBean
	private NotificationService notificationService;

	@MockitoBean
	private AccessLogService accessLogService;

	@MockitoBean
	private SlaReportingService slaReportingService;

	@MockitoBean
	private UserRepository userRepository;

	@MockitoBean
	private JwtUtil jwtUtil;

	@MockitoBean
	private PasswordEncoder passwordEncoder;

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
				.andExpect(content().json("{\"message\":\"Autenticação necessária.\"}"));
	}

	@Test
	void unitsListIsPublic() throws Exception {
		mockMvc.perform(get("/api/v1/units"))
				.andExpect(status().isOk());
	}
}
