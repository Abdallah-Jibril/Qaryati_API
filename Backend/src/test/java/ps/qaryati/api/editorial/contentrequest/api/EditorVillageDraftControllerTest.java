package ps.qaryati.api.editorial.contentrequest.api;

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
import ps.qaryati.api.editorial.contentrequest.api.dto.*;
import ps.qaryati.api.editorial.contentrequest.application.*;
import ps.qaryati.api.security.config.SecurityConfiguration;
import ps.qaryati.api.security.config.JwtTokenVersionValidator;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.infrastructure.StaffUserRepository;
import ps.qaryati.api.shared.error.*;
import ps.qaryati.api.shared.web.CorrelationIdFilter;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Real MVC + Security filter chain. No Boot application or datasource is loaded. */
class EditorVillageDraftControllerTest
{
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            EditorVillageDraftController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean VillageDraftService commands() { return mock(VillageDraftService.class); }
        @Bean VillageDraftQueryService queries() { return mock(VillageDraftQueryService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private VillageDraftService commands;
    private VillageDraftQueryService queries;
    private final UUID owner = UUID.randomUUID(), village = UUID.randomUUID(), request = UUID.randomUUID();

    @BeforeEach void setup()
    {
        context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("JWT_SECRET", Base64.getEncoder().encodeToString(new byte[32]))));
        context.register(WebConfig.class);
        context.refresh();
        StaffUser staffUser = mock(StaffUser.class);
        when(staffUser.getTokenVersion()).thenReturn(0L);
        when(context.getBean(StaffUserRepository.class).findById(owner)).thenReturn(Optional.of(staffUser));
        commands = context.getBean(VillageDraftService.class);
        queries = context.getBean(VillageDraftQueryService.class);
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
    private VillageDraftResponse draft(long version)
    {
        return new VillageDraftResponse(request, village, "DRAFT", version, List.of(), Instant.now(), Instant.now());
    }

    @Test void anonymousIsUnauthorized() throws Exception
    {
        mvc.perform(get("/api/v1/editor/drafts")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
        verifyNoInteractions(queries);
    }
    @Test void rejectsInvalidToken() throws Exception
    {
        mvc.perform(get("/api/v1/editor/drafts").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
    }
    @Test void otherStaffRolesAreForbidden() throws Exception
    {
        for (String role : List.of("ADMIN", "REVISOR"))
            mvc.perform(get("/api/v1/editor/drafts").header("Authorization", bearer(role)))
                    .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        verifyNoInteractions(queries);
    }
    @Test void createsDraftUsingJwtIdentity() throws Exception
    {
        when(commands.save(eq(owner), eq(village), any(), anyString()))
                .thenReturn(new VillageDraftService.SaveResult(true, draft(0)));
        mvc.perform(patch("/api/v1/editor/villages/" + village).header("Authorization", bearer("EDITOR"))
                        .header("X-Correlation-ID", "editor-test").contentType("application/json").content("{}"))
                .andExpect(status().isCreated()).andExpect(header().string("Location", "/api/v1/editor/drafts/" + request))
                .andExpect(jsonPath("$.version").value(0)).andExpect(jsonPath("$.requestId").value(request.toString()));
        verify(commands).save(eq(owner), eq(village), argThat(p -> p.changes().isEmpty()), eq("editor-test"));
    }
    @Test void returnsUpdatedVersion() throws Exception
    {
        when(commands.save(eq(owner), eq(village), any(), anyString()))
                .thenReturn(new VillageDraftService.SaveResult(false, draft(5)));
        mvc.perform(patch("/api/v1/editor/villages/" + village).header("Authorization", bearer("EDITOR"))
                        .contentType("application/json").content("{\"requestId\":\"" + request + "\",\"expectedVersion\":4}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(5));
    }
    @Test void returnsConflictUsingExistingProblemShape() throws Exception
    {
        when(commands.save(any(), any(), any(), anyString())).thenThrow(DraftException.conflict("QRY-EDT-STALE-VERSION"));
        mvc.perform(patch("/api/v1/editor/villages/" + village).header("Authorization", bearer("EDITOR"))
                        .contentType("application/json").content("{}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("QRY-EDT-STALE-VERSION"))
                .andExpect(jsonPath("$.correlationId").isNotEmpty());
    }
    @Test void rejectsForgedOwnerAndWorkflowFields() throws Exception
    {
        for (String body : List.of("{\"editorId\":\"" + owner + "\"}", "{\"status\":\"APPROVED\"}"))
            mvc.perform(patch("/api/v1/editor/villages/" + village).header("Authorization", bearer("EDITOR"))
                            .contentType("application/json").content(body)).andExpect(status().isBadRequest());
        verifyNoInteractions(commands);
    }
    @Test void rejectsMalformedJsonAndWrongTypes() throws Exception
    {
        for (String body : List.of("{", "{\"changes\":[null]}", "{\"expectedVersion\":-1}",
                "{\"changes\":[{\"targetType\":\"UNKNOWN\"}]}"))
            mvc.perform(patch("/api/v1/editor/villages/" + village).header("Authorization", bearer("EDITOR"))
                            .contentType("application/json").content(body)).andExpect(status().isBadRequest());
    }
    @Test void validatesPaginationAndRequiredDeleteVersion() throws Exception
    {
        mvc.perform(get("/api/v1/editor/drafts?size=101").header("Authorization", bearer("EDITOR")))
                .andExpect(status().isBadRequest());
        mvc.perform(delete("/api/v1/editor/drafts/" + request + "/changes/" + UUID.randomUUID())
                        .header("Authorization", bearer("EDITOR")))
                .andExpect(status().isBadRequest());
    }
    @Test void listsAndRetrievesOwnDrafts() throws Exception
    {
        when(queries.list(eq(owner), any())).thenReturn(new VillageDraftPageResponse(List.of(), 0, 20, 0, 0));
        when(queries.get(owner, request)).thenReturn(draft(3));
        mvc.perform(get("/api/v1/editor/drafts").header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/v1/editor/drafts/" + request).header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3));
    }
    @Test void distinguishesOmittedMetadataFromExplicitNull()
    {
        JsonMapper mapper = JsonMapper.builder().build();
        var omitted = mapper.readValue("{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village +
                "\"}", VillageChangeRequest.class);
        var cleared = mapper.readValue("{\"targetType\":\"VILLAGE\",\"targetId\":\"" + village +
                "\",\"changeReason\":null}", VillageChangeRequest.class);
        assertNull(omitted.changeReason());
        assertNotNull(cleared.changeReason());
        assertTrue(cleared.changeReason().isNull());
    }
}
