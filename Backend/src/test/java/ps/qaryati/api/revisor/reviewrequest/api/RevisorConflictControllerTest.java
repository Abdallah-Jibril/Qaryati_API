package ps.qaryati.api.revisor.reviewrequest.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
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
import ps.qaryati.api.revisor.reviewrequest.api.dto.ResolveConflictRequest;
import ps.qaryati.api.revisor.reviewrequest.application.ConflictResolutionService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleException;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictResolutionType;
import ps.qaryati.api.revisor.reviewrequest.domain.ConflictStatus;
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

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RevisorConflictControllerTest
{
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @org.springframework.context.annotation.Import({SecurityConfiguration.class, SecurityProblemHandler.class,
            GlobalExceptionHandler.class, RevisorConflictController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean ConflictResolutionService resolutions() { return mock(ConflictResolutionService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private ConflictResolutionService service;
    private final UUID reviewer = UUID.randomUUID(), requestId = UUID.randomUUID();
    private final UUID cycleId = UUID.randomUUID(), conflictId = UUID.randomUUID();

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
        when(context.getBean(StaffUserRepository.class).findById(reviewer)).thenReturn(Optional.of(staff));
        service = context.getBean(ConflictResolutionService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
    }

    @AfterEach void close() { context.close(); }

    @Test void resolvesOnlyForAuthenticatedRevisorWithAValidBody() throws Exception
    {
        String route = route();
        String body = body("PREFER_STRONGER_EVIDENCE", "Prefer the government census over the later unsourced claim.");
        var command = new ResolveConflictRequest(cycleId, ConflictResolutionType.PREFER_STRONGER_EVIDENCE,
                "Prefer the government census over the later unsourced claim.");
        when(service.resolve(eq(reviewer), eq(requestId), eq(conflictId), eq(command), anyString()))
                .thenReturn(new ConflictResolutionService.Resolution(cycleId, conflictId, ConflictStatus.RESOLVED,
                        command.resolutionType(), command.resolutionReason(), reviewer,
                        Instant.parse("2026-11-30T18:30:00Z")));

        mvc.perform(put(route).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(route).header("Authorization", bearer("EDITOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(put(route).header("Authorization", bearer("REVISOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value("RESOLVED"))
                .andExpect(jsonPath("$.resolutionType").value("PREFER_STRONGER_EVIDENCE"))
                .andExpect(jsonPath("$.resolvedBy").value(reviewer.toString()))
                .andExpect(jsonPath("$._links.review.href")
                        .value("/api/v1/revisor/review-requests/" + requestId));
        verify(service).resolve(eq(reviewer), eq(requestId), eq(conflictId), eq(command), anyString());
    }

    @Test void rejectsInvalidResolutionCycleReasonAndIdentifiers() throws Exception
    {
        String token = bearer("REVISOR");
        for (String invalid : new String[]{"{}", body("UNKNOWN", "Reason"),
                body("NOT_A_CONFLICT", "   "), body("NOT_A_CONFLICT", "x".repeat(501))})
            mvc.perform(put(route()).header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        mvc.perform(put("/api/v1/revisor/review-requests/not-a-uuid/conflicts/" + conflictId + "/resolution")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body("NOT_A_CONFLICT", "The values do not conflict.")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        verifyNoInteractions(service);
    }

    @Test void mapsAssignmentMissingAndFinalStateErrors() throws Exception
    {
        String token = bearer("REVISOR");
        String body = body("KEEP_BOTH_SOURCED_VALUES", "Both values describe distinct sourced periods.");
        for (var error : new ReviewCycleException[]{ReviewCycleException.forbidden(),
                ReviewCycleException.conflictNotFound(), ReviewCycleException.inactive(),
                ReviewCycleException.conflictAlreadyResolved()})
        {
            reset(service);
            when(service.resolve(eq(reviewer), eq(requestId), eq(conflictId), any(), anyString())).thenThrow(error);
            mvc.perform(put(route()).header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().is(error.getStatus().value()))
                    .andExpect(jsonPath("$.errorCode").value(error.getCode()));
        }
    }

    private String route()
    {
        return "/api/v1/revisor/review-requests/" + requestId + "/conflicts/" + conflictId + "/resolution";
    }

    private String body(String type, String reason)
    {
        return "{\"reviewCycleId\":\"" + cycleId + "\",\"resolutionType\":\"" + type
                + "\",\"resolutionReason\":\"" + reason + "\"}";
    }

    private String bearer(String role)
    {
        Instant now = Instant.now();
        return "Bearer " + context.getBean(JwtEncoder.class).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("https://api.qaryati.ps").subject(reviewer.toString())
                        .issuedAt(now).expiresAt(now.plusSeconds(60)).claim("role", role)
                        .claim("tokenVersion", 0).build())).getTokenValue();
    }
}
