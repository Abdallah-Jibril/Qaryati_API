package ps.qaryati.api.revisor.reviewrequest.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.validation.beanvalidation.MethodValidationPostProcessor;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.web.MockServletContext;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueItemResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ApproveReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.RejectReviewRequest;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueuePageResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewRequestDetailResponse;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleException;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewApprovalService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewCycleQueryService;
import ps.qaryati.api.revisor.reviewrequest.application.ReviewRejectionService;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class RevisorReviewQueueControllerTest
{
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    @EnableWebSecurity
    @Import({SecurityConfiguration.class, SecurityProblemHandler.class, GlobalExceptionHandler.class,
            RevisorReviewQueueController.class, JwtTokenVersionValidator.class})
    static class WebConfig
    {
        @Bean ObjectMapper objectMapper() { return JsonMapper.builder().build(); }
        @Bean ReviewCycleQueryService service() { return mock(ReviewCycleQueryService.class); }
        @Bean ReviewApprovalService approvals() { return mock(ReviewApprovalService.class); }
        @Bean ReviewRejectionService rejections() { return mock(ReviewRejectionService.class); }
        @Bean StaffUserRepository staffUsers() { return mock(StaffUserRepository.class); }
        @Bean static MethodValidationPostProcessor methodValidationPostProcessor()
        { return new MethodValidationPostProcessor(); }
    }

    private AnnotationConfigWebApplicationContext context;
    private MockMvc mvc;
    private ReviewCycleQueryService service;
    private final UUID reviewer = UUID.randomUUID(), request = UUID.randomUUID();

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
        service = context.getBean(ReviewCycleQueryService.class);
        mvc = MockMvcBuilders.webAppContextSetup(context).addFilters(new CorrelationIdFilter())
                .apply(springSecurity()).build();
    }

    @AfterEach void close() { context.close(); }

    @Test void approvesOnlyForRevisorAndTheSelectedCycle() throws Exception
    {
        UUID cycle = UUID.randomUUID();
        UUID village = UUID.randomUUID();
        var approvals = context.getBean(ReviewApprovalService.class);
        var input = new ApproveReviewRequest(cycle, null);
        Instant now = Instant.parse("2026-11-29T10:00:00Z");
        when(approvals.approve(eq(reviewer), eq(request), eq(input), anyString()))
                .thenReturn(new ReviewApprovalService.Approval(cycle, village, reviewer, now, 2));
        String route = "/api/v1/revisor/review-requests/" + request + "/approve";
        String body = "{\"reviewCycleId\":\"" + cycle + "\"}";

        mvc.perform(put(route).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(put(route).header("Authorization", bearer("EDITOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(put(route).header("Authorization", bearer("REVISOR"))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(put(route).header("Authorization", bearer("REVISOR"))
                        .contentType(MediaType.TEXT_PLAIN).content(body))
                .andExpect(status().isUnsupportedMediaType());
        mvc.perform(put(route).header("Authorization", bearer("REVISOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.appliedChanges").value(2))
                .andExpect(jsonPath("$._links.village.href").value("/api/v1/geography/villages/" + village));
        verify(approvals).approve(eq(reviewer), eq(request), eq(input), anyString());
    }

    @Test void rejectionRequiresRevisorAndValidCycleAndComment() throws Exception
    {
        UUID cycle = UUID.randomUUID();
        String route = "/api/v1/revisor/review-requests/" + request + "/reject";
        var rejection = new RejectReviewRequest(cycle, "Confirm the year against the cited source.");
        var rejections = context.getBean(ReviewRejectionService.class);
        var json = context.getBean(ObjectMapper.class);
        String valid = json.writeValueAsString(rejection);
        when(rejections.reject(reviewer, request, rejection, "reject-test"))
                .thenReturn(new ReviewRejectionService.Rejection(cycle, reviewer, Instant.EPOCH, rejection.reviewComment()));

        mvc.perform(patch(route).contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(route).header("Authorization", bearer("EDITOR"))
                        .contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isForbidden());
        String token = bearer("REVISOR");
        for (var invalid : List.of(new RejectReviewRequest(null, rejection.reviewComment()),
                new RejectReviewRequest(cycle, null), new RejectReviewRequest(cycle, "  "),
                new RejectReviewRequest(cycle, "x".repeat(501))))
        {
            mvc.perform(patch(route).header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(invalid)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
        }
        mvc.perform(patch(route).header("Authorization", token).contentType(MediaType.TEXT_PLAIN).content(valid))
                .andExpect(status().isUnsupportedMediaType());
        verifyNoInteractions(rejections);

        mvc.perform(patch(route).header("Authorization", token).header(CorrelationIdFilter.HEADER_NAME, "reject-test")
                        .contentType(MediaType.APPLICATION_JSON).content(valid.replace("Confirm", "  Confirm")))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.requestId").value(request.toString()))
                .andExpect(jsonPath("$.reviewCycleId").value(cycle.toString()))
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewComment").value(rejection.reviewComment()))
                .andExpect(jsonPath("$._links.queue.href").value("/api/v1/revisor/review-requests"));
        verify(rejections).reject(reviewer, request, rejection, "reject-test");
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

    @Test void queueRequiresRevisorAndValidPagination() throws Exception
    {
        mvc.perform(get("/api/v1/revisor/review-requests")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/revisor/review-requests").header("Authorization", bearer("EDITOR")))
                .andExpect(status().isForbidden());
        for (String query : List.of("?page=-1", "?size=101", "?sort=RECENT"))
            mvc.perform(get("/api/v1/revisor/review-requests" + query).header("Authorization", bearer("REVISOR")))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
    }

    @Test void queueUsesJwtIdentityAndSort() throws Exception
    {
        when(service.queue(reviewer, 0, 20, ReviewQueueSort.OLDEST))
                .thenReturn(new ReviewQueuePageResponse(List.of(), 0, 20, 0, 0, ReviewQueueSort.OLDEST));
        mvc.perform(get("/api/v1/revisor/review-requests?sort=OLDEST")
                        .header("Authorization", bearer("REVISOR")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.sort").value("OLDEST"))
                .andExpect(jsonPath("$._links.self.href")
                        .value("/api/v1/revisor/review-requests?page=0&size=20&sort=OLDEST"));
        verify(service).queue(reviewer, 0, 20, ReviewQueueSort.OLDEST);
    }

    @Test void detailMapsFeatureErrorsToQaryatiProblems() throws Exception
    {
        for (var error : List.of(ReviewCycleException.forbidden(), ReviewCycleException.notFound(),
                ReviewCycleException.inactive(), ReviewCycleException.integrityFailure()))
        {
            reset(service);
            when(service.detail(reviewer, request)).thenThrow(error);
            mvc.perform(get("/api/v1/revisor/review-requests/" + request)
                            .header("Authorization", bearer("REVISOR")))
                    .andExpect(status().is(error.getStatus().value()))
                    .andExpect(jsonPath("$.errorCode").value(error.getCode()))
                    .andExpect(jsonPath("$.correlationId").isNotEmpty());
        }
        mvc.perform(get("/api/v1/revisor/review-requests/not-a-uuid")
                        .header("Authorization", bearer("REVISOR")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errorCode").value("QRY-VAL-001"));
    }

    @Test void linksTheAssignedQueueAndItsDetailInBothDirections() throws Exception
    {
        UUID cycleId = UUID.randomUUID();
        UUID villageId = UUID.randomUUID();
        Instant submittedAt = Instant.parse("2026-11-29T10:00:00Z");
        String base = "/api/v1/revisor/review-requests";
        var item = new ReviewQueueItemResponse(request, cycleId, 1, villageId, "بيتا", "Beita",
                "UPDATE_VILLAGE", "Village history", submittedAt);
        when(service.queue(reviewer, 1, 1, ReviewQueueSort.NEWEST))
                .thenReturn(new ReviewQueuePageResponse(List.of(item), 1, 1, 3, 3, ReviewQueueSort.NEWEST));
        when(service.detail(reviewer, request)).thenReturn(new ReviewRequestDetailResponse(request, cycleId, 1,
                "PENDING_REVIEW", "IN_REVIEW", item.requestType(), item.title(),
                new ReviewRequestDetailResponse.VillageSummary(villageId, "بيتا", "Beita"), submittedAt,
                "example-snapshot-hash", null, null));

        mvc.perform(get(base).param("page", "1").param("size", "1").header("Authorization", bearer("REVISOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0]._links.self.href").value(base + "/" + request))
                .andExpect(jsonPath("$._links.prev.href").value(base + "?page=0&size=1&sort=NEWEST"))
                .andExpect(jsonPath("$._links.next.href").value(base + "?page=2&size=1&sort=NEWEST"));
        mvc.perform(get(base + "/{requestId}", request).header("Authorization", bearer("REVISOR")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._links.self.href").value(base + "/" + request))
                .andExpect(jsonPath("$._links.queue.href").value(base))
                .andExpect(jsonPath("$._links.reject.href").value(base + "/" + request + "/reject"))
                .andExpect(jsonPath("$._links.reject.method").value("PATCH"));
    }
}
