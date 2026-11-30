package ps.qaryati.api.revisor.dashboard.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import ps.qaryati.api.revisor.dashboard.application.RevisorDashboardService;
import ps.qaryati.api.revisor.dashboard.infrastructure.RevisorDashboardRepository;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.security.config.JwtTokenVersionValidator;
import ps.qaryati.api.security.config.SecurityConfiguration;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.error.SecurityProblemHandler;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class RevisorDashboardControllerTest
{
    private static final String ROUTE = "/api/v1/revisor/dashboard";

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            RevisorDashboardController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean RevisorDashboardService dashboard() { return mock(RevisorDashboardService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private RevisorDashboardService service;
    private final UUID revisorId = UUID.randomUUID();

    @BeforeEach void setup()
    {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("JWT_SECRET", Base64.getEncoder().encodeToString(new byte[32]))));
        context.register(WebConfig.class);
        context.refresh();
        StaffUser staff = mock(StaffUser.class);
        when(staff.getTokenVersion()).thenReturn(0L);
        when(context.getBean(StaffUserRepository.class).findById(revisorId)).thenReturn(Optional.of(staff));
        service = context.getBean(RevisorDashboardService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @AfterEach void close() { context.close(); }

    @Test void returnsScopedWorkloadAndNavigation() throws Exception
    {
        when(service.summary(revisorId)).thenReturn(new RevisorDashboardRepository.Counts(3, 7, 2, 5));

        mvc.perform(get(ROUTE).header("Authorization", bearer("REVISOR")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.assignedReviewRequests").value(3))
                .andExpect(jsonPath("$.pendingCitationAssessments").value(7))
                .andExpect(jsonPath("$.unresolvedConflicts").value(2))
                .andExpect(jsonPath("$.pendingVisitorCorrections").value(5))
                .andExpect(jsonPath("$._links.self.href").value(ROUTE))
                .andExpect(jsonPath("$._links.assignedReviewRequests.href")
                        .value("/api/v1/revisor/review-requests"))
                .andExpect(jsonPath("$._links.pendingCitationAssessments.href")
                        .value("/api/v1/revisor/source-citations?status=PENDING"))
                .andExpect(jsonPath("$._links.pendingVisitorCorrections.href")
                        .value("/api/v1/revisor/visitor-correction-suggestions?status=SUBMITTED"))
                .andExpect(jsonPath("$._links.auditLogSavedViews.href")
                        .value("/api/v1/revisor/audit-log-saved-views"));
        verify(service).summary(revisorId);
    }

    @Test void returnsConsistentZeroState() throws Exception
    {
        when(service.summary(revisorId)).thenReturn(new RevisorDashboardRepository.Counts(0, 0, 0, 0));

        mvc.perform(get(ROUTE).header("Authorization", bearer("REVISOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignedReviewRequests").value(0))
                .andExpect(jsonPath("$.pendingCitationAssessments").value(0))
                .andExpect(jsonPath("$.unresolvedConflicts").value(0))
                .andExpect(jsonPath("$.pendingVisitorCorrections").value(0));
    }

    @Test void requiresAuthenticationAndRevisorRole() throws Exception
    {
        mvc.perform(get(ROUTE)).andExpect(status().isUnauthorized());
        mvc.perform(get(ROUTE).header("Authorization", bearer("EDITOR"))).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    private String bearer(String role)
    {
        Instant now = Instant.now();
        return "Bearer " + context.getBean(JwtEncoder.class).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("https://api.qaryati.ps").subject(revisorId.toString())
                        .issuedAt(now).expiresAt(now.plusSeconds(60)).claim("role", role)
                        .claim("tokenVersion", 0).build())).getTokenValue();
    }
}
