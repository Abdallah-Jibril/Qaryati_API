package ps.qaryati.api.reference.citationassessment.api;

import org.junit.jupiter.api.*;
import org.springframework.context.annotation.*;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import ps.qaryati.api.reference.citationassessment.api.dto.*;
import ps.qaryati.api.reference.citationassessment.application.*;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.security.config.*;
import ps.qaryati.api.shared.error.*;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class CitationAssessmentControllerTest
{
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            CitationAssessmentController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean CitationAssessmentQueryService queries() { return mock(CitationAssessmentQueryService.class); }
        @Bean CitationAssessmentCommandService commands() { return mock(CitationAssessmentCommandService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private CitationAssessmentQueryService queries;
    private CitationAssessmentCommandService commands;
    private final UUID revisor = UUID.randomUUID(), citation = UUID.randomUUID();

    @BeforeEach void setUp()
    {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("JWT_SECRET", Base64.getEncoder().encodeToString(new byte[32]))));
        context.register(WebConfig.class);
        context.refresh();
        StaffUser user = mock(StaffUser.class);
        when(user.getTokenVersion()).thenReturn(0L);
        when(context.getBean(StaffUserRepository.class).findById(revisor)).thenReturn(Optional.of(user));
        queries = context.getBean(CitationAssessmentQueryService.class);
        commands = context.getBean(CitationAssessmentCommandService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
    }
    @AfterEach void close() { context.close(); }

    @Test void revisorCanListCitationsSelectedForThemByEditor() throws Exception
    {
        when(queries.list(eq(revisor), any())).thenReturn(new CitationAssessmentPageResponse(List.of(), 0, 20, 0, 0));
        mvc.perform(get("/api/v1/revisor/source-citations").header("Authorization", bearer("REVISOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.size").value(20));
        verify(queries).list(eq(revisor), argThat(search -> search.status().name().equals("PENDING")));
    }

    @Test void editorAndAdminAreForbidden() throws Exception
    {
        for (String role : List.of("EDITOR", "ADMIN"))
            mvc.perform(get("/api/v1/revisor/source-citations").header("Authorization", bearer(role)))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.errorCode").value("QRY-AUTH-005"));
        verifyNoInteractions(queries);
    }

    @Test void anonymousRequestIsUnauthorized() throws Exception
    {
        mvc.perform(get("/api/v1/revisor/source-citations")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("QRY-AUTH-004"));
    }

    @Test void revisorCanSubmitAssessment() throws Exception
    {
        mvc.perform(put("/api/v1/revisor/source-citations/" + citation + "/assessment")
                        .header("Authorization", bearer("REVISOR")).contentType("application/json")
                        .content("{\"evidenceStatus\":\"REJECTED\",\"assessmentNote\":\"Not supported.\"}"))
                .andExpect(status().isOk());
        verify(commands).assess(eq(revisor), eq(citation), argThat(r -> r.assessmentNote().equals("Not supported.")), anyString());
    }

    @Test void structuredAssessmentErrorIsReturned() throws Exception
    {
        when(queries.get(revisor, citation)).thenThrow(CitationAssessmentStateException.requestNotPendingReview());
        mvc.perform(get("/api/v1/revisor/source-citations/" + citation)
                        .header("Authorization", bearer("REVISOR")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("QRY-REF-006"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }

    @Test void invalidPaginationAndPendingDecisionAreRejected() throws Exception
    {
        mvc.perform(get("/api/v1/revisor/source-citations?size=101").header("Authorization", bearer("REVISOR")))
                .andExpect(status().isBadRequest());
        mvc.perform(put("/api/v1/revisor/source-citations/" + citation + "/assessment")
                        .header("Authorization", bearer("REVISOR")).contentType("application/json")
                        .content("{\"evidenceStatus\":\"PENDING\"}"))
                .andExpect(status().isBadRequest());
    }

    private String bearer(String role)
    {
        Instant now = Instant.now();
        return "Bearer " + context.getBean(JwtEncoder.class).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("https://api.qaryati.ps").subject(revisor.toString())
                        .issuedAt(now).expiresAt(now.plusSeconds(60)).claim("role", role)
                        .claim("tokenVersion", 0).build())).getTokenValue();
    }
}
