package ps.qaryati.api.editor.reviewfeedback.api;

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
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import ps.qaryati.api.editor.reviewfeedback.api.dto.ReviewFeedbackResponse;
import ps.qaryati.api.editor.reviewfeedback.application.EditorReviewFeedbackService;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.security.config.JwtTokenVersionValidator;
import ps.qaryati.api.security.config.SecurityConfiguration;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.error.SecurityProblemHandler;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class EditorReviewFeedbackControllerTest
{
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            EditorReviewFeedbackController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean EditorReviewFeedbackService feedback() { return mock(EditorReviewFeedbackService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private final UUID owner = UUID.randomUUID();
    private final UUID submission = UUID.randomUUID();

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
        when(context.getBean(StaffUserRepository.class).findById(owner)).thenReturn(Optional.of(staff));
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
    }

    @AfterEach void close() { context.close(); }

    private String bearer(String role)
    {
        Instant now = Instant.now();
        return "Bearer " + context.getBean(JwtEncoder.class).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("https://api.qaryati.ps").subject(owner.toString())
                        .issuedAt(now).expiresAt(now.plusSeconds(60)).claim("role", role)
                        .claim("tokenVersion", 0).build())).getTokenValue();
    }

    @Test void enforcesAuthenticationAndEditorRole() throws Exception
    {
        String path = "/api/v1/editor/submissions/" + submission + "/review";
        mvc.perform(get(path)).andExpect(status().isUnauthorized());
        mvc.perform(get(path).header("Authorization", bearer("REVISOR"))).andExpect(status().isForbidden());
        verifyNoInteractions(context.getBean(EditorReviewFeedbackService.class));
    }

    @Test void returnsFeedbackAndRejectsMalformedUuid() throws Exception
    {
        var service = context.getBean(EditorReviewFeedbackService.class);
        when(service.get(owner, submission)).thenReturn(new ReviewFeedbackResponse(submission, "REJECTED", 2, 1,
                List.of(new ReviewFeedbackResponse.Cycle(UUID.randomUUID(), 1, "REJECTED", "REJECTED",
                        "Attach a source", Instant.parse("2026-10-02T10:00:00Z"),
                        Instant.parse("2026-10-03T10:20:00Z"),
                        new ReviewFeedbackResponse.Reviewer(UUID.randomUUID(), "Revisor"))), Map.of()));
        mvc.perform(get("/api/v1/editor/submissions/{id}/review", submission)
                        .header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.reviewCycles[0].reviewComment").value("Attach a source"));
        mvc.perform(get("/api/v1/editor/submissions/not-a-uuid/review")
                        .header("Authorization", bearer("EDITOR")))
                .andExpect(status().isBadRequest());
    }
}
