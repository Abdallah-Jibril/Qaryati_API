package ps.qaryati.api.editor.resubmission.api;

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
import ps.qaryati.api.editor.resubmission.api.dto.ResubmissionResponse;
import ps.qaryati.api.editor.villagedraft.application.VillageSubmissionService;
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
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Verifies request validation and the real Editor security chain around resubmission. */
class EditorResubmissionControllerTest
{
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            EditorResubmissionController.class, ResubmissionHypermediaAssembler.class,
            JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean VillageSubmissionService submissions() { return mock(VillageSubmissionService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private final UUID editor = UUID.randomUUID();
    private final UUID submission = UUID.randomUUID();
    private final UUID revisor = UUID.randomUUID();

    @BeforeEach void setUp()
    {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("JWT_SECRET", Base64.getEncoder().encodeToString(new byte[32]))));
        context.register(WebConfig.class);
        context.refresh();
        StaffUser account = mock(StaffUser.class);
        when(account.getTokenVersion()).thenReturn(0L);
        when(context.getBean(StaffUserRepository.class).findById(editor)).thenReturn(Optional.of(account));
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
    }

    @AfterEach void close() { context.close(); }

    private String bearer(String role)
    {
        Instant now = Instant.now();
        return "Bearer " + context.getBean(JwtEncoder.class).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("https://api.qaryati.ps").subject(editor.toString())
                        .issuedAt(now).expiresAt(now.plusSeconds(60)).claim("role", role)
                        .claim("tokenVersion", 0).build())).getTokenValue();
    }

    private String path() { return "/api/v1/editor/submissions/" + submission + "/resubmit"; }
    private String body() { return "{\"expectedVersion\":3,\"revisorId\":\"" + revisor + "\"}"; }

    @Test void resubmitsWithVersionAndRelativeNavigation() throws Exception
    {
        var response = new ResubmissionResponse(submission, "PENDING_REVIEW", 2, 4, Instant.parse("2026-12-01T10:00:00Z"));
        when(context.getBean(VillageSubmissionService.class).resubmit(editor, submission, 3, revisor, "edt08-test"))
                .thenReturn(response);

        mvc.perform(post(path()).header("Authorization", bearer("EDITOR"))
                        .header("X-Correlation-ID", "edt08-test").contentType("application/json").content(body()))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.submissionId").value(submission.toString()))
                .andExpect(jsonPath("$.revision").value(2))
                .andExpect(jsonPath("$.version").value(4))
                .andExpect(jsonPath("$._links.review.href")
                        .value("/api/v1/editor/submissions/" + submission + "/review"))
                .andExpect(jsonPath("$._links.review.method").value("GET"))
                .andExpect(jsonPath("$._links.withdraw.href")
                        .value("/api/v1/editor/submissions/" + submission + "/withdraw"))
                .andExpect(jsonPath("$._links.withdraw.method").value("POST"));
        verify(context.getBean(VillageSubmissionService.class)).resubmit(editor, submission, 3, revisor, "edt08-test");
    }

    @Test void requiresAuthenticationAndEditorRole() throws Exception
    {
        mvc.perform(post(path()).contentType("application/json").content(body()))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path()).header("Authorization", bearer("REVISOR"))
                        .contentType("application/json").content(body()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(context.getBean(VillageSubmissionService.class));
    }

    @Test void rejectsInvalidBodyAndIdentifierBeforeService() throws Exception
    {
        mvc.perform(post(path()).header("Authorization", bearer("EDITOR"))
                        .contentType("application/json").content("{\"expectedVersion\":-1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/editor/submissions/not-a-uuid/resubmit")
                        .header("Authorization", bearer("EDITOR"))
                        .contentType("application/json").content(body()))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(context.getBean(VillageSubmissionService.class));
    }

    @Test void rejectsPreliminaryEditorNoteInsteadOfSilentlyIgnoringIt() throws Exception
    {
        mvc.perform(post(path()).header("Authorization", bearer("EDITOR"))
                        .contentType("application/json")
                        .content("{\"expectedVersion\":3,\"revisorId\":\"" + revisor
                                + "\",\"editorNote\":\"Added requested source\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(context.getBean(VillageSubmissionService.class));
    }
}
