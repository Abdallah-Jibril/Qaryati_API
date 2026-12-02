package ps.qaryati.api.editor.withdrawal;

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
import ps.qaryati.api.editor.withdrawal.api.EditorWithdrawalController;
import ps.qaryati.api.editor.withdrawal.api.dto.WithdrawSubmissionResponse;
import ps.qaryati.api.editor.withdrawal.application.EditorWithdrawalService;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.security.config.JwtTokenVersionValidator;
import ps.qaryati.api.security.config.SecurityConfiguration;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import ps.qaryati.api.shared.error.SecurityProblemHandler;
import ps.qaryati.api.shared.web.ApiLink;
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

class EditorWithdrawalControllerTest
{
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            EditorWithdrawalController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper mapper() { return JsonMapper.builder().build(); }
        @Bean EditorWithdrawalService withdrawals() { return mock(EditorWithdrawalService.class); }
        @Bean StaffUserRepository users() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private final UUID editor = UUID.randomUUID(), request = UUID.randomUUID(), cycle = UUID.randomUUID();

    @BeforeEach void setup()
    {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("JWT_SECRET", Base64.getEncoder().encodeToString(new byte[32]))));
        context.register(WebConfig.class);
        context.refresh();
        StaffUser user = mock(StaffUser.class);
        when(user.getTokenVersion()).thenReturn(0L);
        when(context.getBean(StaffUserRepository.class).findById(editor)).thenReturn(Optional.of(user));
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

    @Test void authenticatedOwnerGetsWithdrawalResponseAndLinks() throws Exception
    {
        when(context.getBean(EditorWithdrawalService.class).withdraw(editor, request, "Wrong source", 3,
                "edt09-test")).thenReturn(new WithdrawSubmissionResponse(request, "DRAFT", 4, cycle,
                Instant.parse("2026-12-01T10:00:00Z"), Map.of("draft",
                new ApiLink("/api/v1/editor/drafts/" + request, "GET"))));
        mvc.perform(post("/api/v1/editor/submissions/" + request + "/withdraw")
                        .header("Authorization", bearer("EDITOR"))
                        .header("X-Correlation-ID", "edt09-test")
                        .contentType("application/json")
                        .content("{\"reason\":\"Wrong source\",\"expectedVersion\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.version").value(4))
                .andExpect(jsonPath("$._links.draft.method").value("GET"));
    }

    @Test void requiresAuthenticationRoleValidUuidAndBody() throws Exception
    {
        String path = "/api/v1/editor/submissions/" + request + "/withdraw";
        String body = "{\"reason\":\"Wrong source\",\"expectedVersion\":3}";
        mvc.perform(post(path).contentType("application/json").content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization", bearer("REVISOR"))
                        .contentType("application/json").content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/editor/submissions/invalid/withdraw")
                        .header("Authorization", bearer("EDITOR"))
                        .contentType("application/json").content(body))
                .andExpect(status().isBadRequest());
        for (String invalid : new String[]{"{}", "{\"reason\":\" \",\"expectedVersion\":1}",
                "{\"reason\":\"Valid\",\"expectedVersion\":-1}"})
            mvc.perform(post(path).header("Authorization", bearer("EDITOR"))
                            .contentType("application/json").content(invalid))
                    .andExpect(status().isBadRequest());
        verifyNoInteractions(context.getBean(EditorWithdrawalService.class));
    }
}
