package ps.qaryati.api.audit.savedview.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import ps.qaryati.api.audit.savedview.api.dto.*;
import ps.qaryati.api.audit.savedview.application.AuditLogSavedViewException;
import ps.qaryati.api.audit.savedview.application.AuditLogSavedViewService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RevisorAuditLogSavedViewControllerTest
{
    private static final String ROUTE = "/api/v1/revisor/audit-log-saved-views";

    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            RevisorAuditLogSavedViewController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean AuditLogSavedViewService savedViews() { return mock(AuditLogSavedViewService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private AuditLogSavedViewService service;
    private final UUID revisor = UUID.randomUUID(), viewId = UUID.randomUUID();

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
        when(context.getBean(StaffUserRepository.class).findById(revisor)).thenReturn(Optional.of(staff));
        service = context.getBean(AuditLogSavedViewService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
    }

    @AfterEach void close() { context.close(); }

    @Test void allOperationsRequireAnAuthenticatedRevisor() throws Exception
    {
        String body = validBody();
        mvc.perform(get(ROUTE)).andExpect(status().isUnauthorized());
        mvc.perform(post(ROUTE).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(ROUTE + "/" + viewId).header("Authorization", bearer("EDITOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test void createsListsAndUpdatesOwnedSavedViews() throws Exception
    {
        var json = context.getBean(ObjectMapper.class);
        var request = json.readValue(validBody(), SaveAuditLogViewRequest.class);
        var response = new AuditLogSavedViewResponse(viewId, request.name(), request.filters(),
                Instant.parse("2026-11-30T18:00:00Z"), Instant.parse("2026-11-30T18:00:00Z"));
        when(service.create(revisor, request)).thenReturn(response);
        when(service.list(revisor)).thenReturn(new AuditLogSavedViewListResponse(List.of(response)));
        when(service.update(revisor, viewId, request)).thenReturn(response);
        String token = bearer("REVISOR");

        mvc.perform(post(ROUTE).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isCreated()).andExpect(header().string("Location", ROUTE + "/" + viewId))
                .andExpect(jsonPath("$.name").value("My review decisions"));
        mvc.perform(get(ROUTE).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.content[0].id").value(viewId.toString()));
        mvc.perform(put(ROUTE + "/" + viewId).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.filters.action").value("REVIEW_APPROVED"));
    }

    @Test void rejectsInvalidBodiesAndIdentifiers() throws Exception
    {
        String token = bearer("REVISOR");
        for (String body : List.of("{}", "{\"name\":\"   \",\"filters\":{}}",
                "{\"name\":\"View\",\"filters\":{\"action\":\"invalid\"}}",
                "{\"name\":\"View\",\"filters\":{\"from\":\"2026-12-31T00:00:00Z\",\"to\":\"2026-01-01T00:00:00Z\"}}"))
            mvc.perform(post(ROUTE).header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        mvc.perform(put(ROUTE + "/not-a-uuid").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
    }

    @Test void mapsMissingOwnershipAndDuplicateNames() throws Exception
    {
        String token = bearer("REVISOR");
        when(service.update(eq(revisor), eq(viewId), any())).thenThrow(AuditLogSavedViewException.notFound());
        mvc.perform(put(ROUTE + "/" + viewId).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.errorCode").value("QRY-AUD-002"));

        when(service.create(eq(revisor), any())).thenThrow(AuditLogSavedViewException.duplicateName());
        mvc.perform(post(ROUTE).header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(validBody()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("QRY-AUD-003"));
    }

    private String validBody()
    {
        return "{\"name\":\"My review decisions\",\"filters\":{\"action\":\"REVIEW_APPROVED\","
                + "\"villageId\":\"f8d25872-3658-4dca-997d-27968b733766\","
                + "\"from\":\"2026-01-01T00:00:00Z\",\"to\":\"2026-12-31T23:59:59Z\"}}";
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
