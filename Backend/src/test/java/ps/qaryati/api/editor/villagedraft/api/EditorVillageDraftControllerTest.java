package ps.qaryati.api.editor.villagedraft.api;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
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
import ps.qaryati.api.editor.deletedraft.api.EditorDraftDeletionController;
import ps.qaryati.api.editor.villagedraft.api.dto.*;
import ps.qaryati.api.editor.villagedraft.application.*;
import ps.qaryati.api.editor.villagedraft.infrastructure.DraftLinkAvailabilityRepository;
import ps.qaryati.api.editor.villagedraft.domain.*;
import ps.qaryati.api.security.config.SecurityConfiguration;
import ps.qaryati.api.security.config.JwtTokenVersionValidator;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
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
            EditorVillageDraftController.class, EditorDraftDeletionController.class, DraftHypermediaAssembler.class,
            DraftLinkPolicy.class, JwtTokenVersionValidator.class})

    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean VillageDraftService commands() { return mock(VillageDraftService.class); }
        @Bean VillageDraftQueryService queries() { return mock(VillageDraftQueryService.class); }
        @Bean DraftLinkAvailabilityRepository links() { return mock(DraftLinkAvailabilityRepository.class); }
        @Bean ResubmissionLinkPolicy resubmissionLinks() { return mock(ResubmissionLinkPolicy.class); }
        @Bean VillageSubmissionService submissions() { return mock(VillageSubmissionService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private long linkVersion;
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
        when(context.getBean(DraftLinkAvailabilityRepository.class).findAvailable(eq(owner), any()))
                .thenAnswer(call -> {
                    var row = mock(DraftLinkAvailabilityRepository.Availability.class);
                    when(row.getRequestId()).thenReturn(request);
                    when(row.getVillageId()).thenReturn(village);
                    when(row.getVillageStatus()).thenReturn("PUBLISHED");
                    when(row.getDeletable()).thenReturn(true);
                    when(row.getVersion()).thenAnswer(ignored -> linkVersion);
                    return List.of(row);
                });
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
    }
    @AfterEach void close() { context.close(); }
    private String bearer(String role)
    {
        return bearer(role, owner.toString());
    }
    private String bearer(String role, String subject)
    {
        Instant now = Instant.now();
        return "Bearer " + context.getBean(JwtEncoder.class).encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(),
                JwtClaimsSet.builder().issuer("https://api.qaryati.ps").subject(subject)
                        .issuedAt(now).expiresAt(now.plusSeconds(60)).claim("role", role)
                        .claim("tokenVersion", 0).build())).getTokenValue();
    }
    private DraftLinkAvailabilityRepository.Availability availability(boolean deletable)
    {
        var row = mock(DraftLinkAvailabilityRepository.Availability.class);
        when(row.getRequestId()).thenReturn(request);
        when(row.getVillageId()).thenReturn(village);
        when(row.getVersion()).thenAnswer(ignored -> linkVersion);
        when(row.getVillageStatus()).thenReturn("PUBLISHED");
        when(row.getDeletable()).thenReturn(deletable);
        return row;
    }

    private VillageDraftResponse draft(long version)
    {
        linkVersion = version;
        return new VillageDraftResponse(request, village, "DRAFT", version, List.of(), Instant.now(), Instant.now());
    }

    @Test void submitsOwnedDraftWithVersionAndCorrelation() throws Exception
    {
        var result = new VillageSubmissionResponse(request, "PENDING_REVIEW", 4, Instant.now());
        when(context.getBean(VillageSubmissionService.class).submit(owner, request, 3L, village, "edt06-test"))
                .thenReturn(result);
        mvc.perform(post("/api/v1/editor/drafts/" + request + "/submit")
                        .header("Authorization", bearer("EDITOR")).header("X-Correlation-ID", "edt06-test")
                        .contentType("application/json").content("{\"expectedVersion\":3,\"revisorId\":\"" + village + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.submissionId").value(request.toString()))
                .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
                .andExpect(jsonPath("$.version").value(4));
    }

    @Test void submitRequiresAuthenticationRoleAndValidVersion() throws Exception
    {
        String path = "/api/v1/editor/drafts/" + request + "/submit";
        mvc.perform(post(path).contentType("application/json").content("{\"expectedVersion\":0}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post(path).header("Authorization", bearer("REVISOR"))
                        .contentType("application/json").content("{\"expectedVersion\":0}"))
                .andExpect(status().isForbidden());
        for (String body : List.of("{}", "{\"expectedVersion\":null}", "{\"expectedVersion\":-1}"))
            mvc.perform(post(path).header("Authorization", bearer("EDITOR"))
                            .contentType("application/json").content(body))
                    .andExpect(status().isBadRequest());
        verifyNoInteractions(context.getBean(VillageSubmissionService.class));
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
    @ParameterizedTest
    @EnumSource(value = AccountStatus.class, names = {"SUSPENDED", "DISABLED"})
    void accountStatusChangeInvalidatesExistingEditorTokenBeforeLoadingDraftLinks(AccountStatus status) throws Exception
    {
        StaffUser staff = new StaffUser(UUID.randomUUID(), "Test Editor", "editor@example.test",
                "unused-test-hash", ps.qaryati.api.security.authentication.domain.StaffRole.EDITOR);
        when(context.getBean(StaffUserRepository.class).findById(owner)).thenReturn(Optional.of(staff));
        String token = bearer("EDITOR");
        staff.changeAccountStatus(status);
        mvc.perform(get("/api/v1/editor/drafts").header("Authorization", token))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$._links").doesNotExist());
        verifyNoInteractions(commands, queries, context.getBean(DraftLinkAvailabilityRepository.class));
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
                .andExpect(jsonPath("$._links.update.method").value("PATCH"))
                .andExpect(jsonPath("$._links.delete.href").value("/api/v1/editor/drafts/" + request + "?expectedVersion=0"))
                .andExpect(jsonPath("$._links.self.href").value("/api/v1/editor/drafts/" + request))
                .andExpect(jsonPath("$._links.village.href").value("/api/v1/geography/villages/" + village))
                .andExpect(jsonPath("$._links.drafts.method").value("GET"))
                .andExpect(jsonPath("$.version").value(0)).andExpect(jsonPath("$.requestId").value(request.toString()));
        verify(commands).save(eq(owner), eq(village), argThat(p -> p.changes().isEmpty()), eq("editor-test"));
    }
    @Test void returnsUpdatedVersion() throws Exception
    {
        when(commands.save(eq(owner), eq(village), any(), anyString()))
                .thenReturn(new VillageDraftService.SaveResult(false, draft(5)));
        mvc.perform(patch("/api/v1/editor/villages/" + village).header("Authorization", bearer("EDITOR"))
                        .contentType("application/json").content("{\"requestId\":\"" + request + "\",\"expectedVersion\":4}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(5))
                .andExpect(jsonPath("$._links.delete.href").value("/api/v1/editor/drafts/" + request + "?expectedVersion=5"))
                .andExpect(jsonPath("$._links.update.href").value("/api/v1/editor/villages/" + village));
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
    private VillageDraftResponse draftWithChanges(long version, UUID... ids)
    {
        var root = draft(version);
        return new VillageDraftResponse(request, village, "DRAFT", version,
                Arrays.stream(ids).map(id -> new ContentChangeResponse(id, ChangeOperation.UPDATE,
                        TargetType.VILLAGE, village, "historicalOverview", null,
                        JsonMapper.builder().build().getNodeFactory().stringNode("Proposed"), null, List.of())).toList(),
                root.createdAt(), root.updatedAt());
    }

    @Test void followsGeneratedRemovalLinksAndRefreshesVersionsIncludingFinalChange() throws Exception
    {
        UUID first = UUID.randomUUID(), second = UUID.randomUUID();
        when(queries.get(owner, request)).thenReturn(draftWithChanges(7, first, second));
        var response = mvc.perform(get("/api/v1/editor/drafts/" + request)
                        .header("Authorization", bearer("EDITOR"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.changes[0]._links.removeChange.method").value("DELETE"))
                .andExpect(jsonPath("$.changes[0]._links.removeChange.href").value(
                        "/api/v1/editor/drafts/" + request + "/changes/" + first + "?expectedVersion=7"))
                .andReturn().getResponse().getContentAsString();
        var mapper = JsonMapper.builder().build();
        String href = mapper.readTree(response).path("changes").get(0).path("_links").path("removeChange").path("href").asText();
        when(commands.remove(eq(owner), eq(request), eq(first), eq(7L), anyString()))
                .thenReturn(draftWithChanges(8, second));
        var removed = mvc.perform(delete(href).header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.changes.length()").value(1))
                .andExpect(jsonPath("$.changes[0].changeId").value(second.toString()))
                .andExpect(jsonPath("$.changes[0]._links.removeChange.href").value(
                        "/api/v1/editor/drafts/" + request + "/changes/" + second + "?expectedVersion=8"))
                .andExpect(jsonPath("$.version").value(8)).andReturn().getResponse().getContentAsString();
        String finalHref = mapper.readTree(removed).path("changes").get(0).path("_links").path("removeChange").path("href").asText();
        when(commands.remove(eq(owner), eq(request), eq(second), eq(8L), anyString())).thenReturn(draft(9));
        mvc.perform(delete(finalHref).header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.changes").isEmpty())
                .andExpect(jsonPath("$.status").value("DRAFT")).andExpect(jsonPath("$.version").value(9))
                .andExpect(jsonPath("$._links.self.href").value("/api/v1/editor/drafts/" + request));
        verify(commands).remove(eq(owner), eq(request), eq(first), eq(7L), anyString());
        verify(commands).remove(eq(owner), eq(request), eq(second), eq(8L), anyString());
    }

    @Test void ownershipAndStaleErrorsHaveNoHypermedia() throws Exception
    {
        when(queries.get(owner, request)).thenThrow(DraftException.notFound());
        mvc.perform(get("/api/v1/editor/drafts/" + request).header("Authorization", bearer("EDITOR")))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$._links").doesNotExist());
        when(commands.remove(eq(owner), eq(request), any(), eq(1L), anyString()))
                .thenThrow(DraftException.conflict("QRY-EDT-STALE-VERSION"));
        mvc.perform(delete("/api/v1/editor/drafts/" + request + "/changes/" + UUID.randomUUID() + "?expectedVersion=1")
                        .header("Authorization", bearer("EDITOR")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("QRY-EDT-STALE-VERSION"))
                .andExpect(jsonPath("$._links").doesNotExist());

    }

    @Test void deletesWithEmpty204AndRejectsMissingVersionAndOtherRoles() throws Exception
    {
        String url = "/api/v1/editor/drafts/" + request;
        mvc.perform(delete(url + "?expectedVersion=0").header("Authorization", bearer("EDITOR")))
                .andExpect(status().isNoContent()).andExpect(content().string(""))
                .andExpect(header().string("Link", "</api/v1/editor/drafts>; rel=\"drafts\""));
        verify(commands).deleteDraft(eq(owner), eq(request), eq(0L), anyString());
        mvc.perform(delete(url).header("Authorization", bearer("EDITOR"))).andExpect(status().isBadRequest());
        mvc.perform(delete(url + "?expectedVersion=x").header("Authorization", bearer("EDITOR")))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(url + "?expectedVersion=0")).andExpect(status().isUnauthorized());
        mvc.perform(delete(url + "?expectedVersion=0").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        for (String role : List.of("ADMIN", "REVISOR"))
            mvc.perform(delete(url + "?expectedVersion=0").header("Authorization", bearer(role)))
                    .andExpect(status().isForbidden());
    }

    @Test void draftResponsesExposeDeleteOnlyForMatchingEligibleVersion() throws Exception
    {
        var links = context.getBean(DraftLinkAvailabilityRepository.class);
        when(queries.get(owner, request)).thenReturn(draft(3));
        linkVersion = 3;
        var eligible = availability(true);
        when(links.findAvailable(owner, List.of(request))).thenReturn(List.of(eligible));
        mvc.perform(get("/api/v1/editor/drafts/" + request).header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.delete.href").value(
                        "/api/v1/editor/drafts/" + request + "?expectedVersion=3"))
                .andExpect(jsonPath("$._links.delete.method").value("DELETE"));

        linkVersion = 4;
        mvc.perform(get("/api/v1/editor/drafts/" + request).header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$._links.delete").doesNotExist());
    }

    @Test void emptyDraftListHasNoDeleteLinks() throws Exception
    {
        when(queries.list(eq(owner), any())).thenReturn(new VillageDraftPageResponse(List.of(), 0, 20, 0, 0));
        mvc.perform(get("/api/v1/editor/drafts").header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        verify(context.getBean(DraftLinkAvailabilityRepository.class), never()).findAvailable(owner, List.of());
    }

    @Test void deleteVersionConflictKeepsExistingProblemResponse() throws Exception
    {
        doThrow(DraftException.conflict("QRY-EDT-STALE-VERSION"))
                .when(commands).deleteDraft(eq(owner), eq(request), eq(2L), anyString());
        mvc.perform(delete("/api/v1/editor/drafts/" + request + "?expectedVersion=2")
                        .header("Authorization", bearer("EDITOR")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("QRY-EDT-STALE-VERSION"));
    }

    @Test void removeChangeRefreshesIntegratedDeleteLink() throws Exception
    {
        UUID change = UUID.randomUUID();
        when(commands.remove(eq(owner), eq(request), eq(change), eq(2L), anyString())).thenReturn(draft(3));
        var eligible = availability(true);
        when(context.getBean(DraftLinkAvailabilityRepository.class).findAvailable(owner, List.of(request)))
                .thenReturn(List.of(eligible));
        mvc.perform(delete("/api/v1/editor/drafts/" + request + "/changes/" + change + "?expectedVersion=2")
                        .header("Authorization", bearer("EDITOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.version").value(3))
                .andExpect(jsonPath("$._links.delete.href").value("/api/v1/editor/drafts/" + request + "?expectedVersion=3"))
                .andExpect(jsonPath("$._links.delete.method").value("DELETE"));
    }

    @Test void rejectsAuthenticatedEditorWithInvalidUuidSubject() throws Exception
    {
        mvc.perform(get("/api/v1/editor/drafts").header("Authorization", bearer("EDITOR", "invalid-subject")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("QRY-AUTH-004"));
        verifyNoInteractions(queries);
    }

    @Test void controllerRejectsInvalidPrincipalWhenInvokedDirectly()
    {
        var controller = context.getBean(EditorVillageDraftController.class);
        Jwt invalid = Jwt.withTokenValue("test").header("alg", "HS256")
                .subject("invalid-subject").claim("role", "EDITOR").build();
        assertEquals("QRY-EDT-INVALID-IDENTITY", assertThrows(DraftException.class,
                () -> controller.get(invalid, request)).getCode());
        assertEquals("QRY-EDT-FORBIDDEN", assertThrows(DraftException.class,
                () -> controller.get(null, request)).getCode());
        Jwt otherRole = Jwt.withTokenValue("test").header("alg", "HS256")
                .subject(owner.toString()).claim("role", "ADMIN").build();
        assertEquals("QRY-EDT-FORBIDDEN", assertThrows(DraftException.class,
                () -> controller.get(otherRole, request)).getCode());
        Jwt missingSubject = Jwt.withTokenValue("test").header("alg", "HS256")
                .claim("role", "EDITOR").build();
        assertEquals("QRY-EDT-INVALID-IDENTITY", assertThrows(DraftException.class,
                () -> controller.get(missingSubject, request)).getCode());
        verifyNoInteractions(queries);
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
