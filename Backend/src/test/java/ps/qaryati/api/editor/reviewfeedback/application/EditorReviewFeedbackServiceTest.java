package ps.qaryati.api.editor.reviewfeedback.application;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ps.qaryati.api.editor.reviewfeedback.api.dto.ReviewFeedbackResponse;
import ps.qaryati.api.editor.reviewfeedback.infrastructure.EditorReviewFeedbackRepository;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EditorReviewFeedbackServiceTest
{
    @Mock EditorReviewFeedbackRepository repository;
    @InjectMocks EditorReviewFeedbackService service;

    private final UUID editor = UUID.randomUUID();
    private final UUID request = UUID.randomUUID();

    @Test
    void returnsAllCyclesNewestFirstWithReviewerAndDecision()
    {
        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "REJECTED", 4, 2)));
        var reviewer = new ReviewFeedbackResponse.Reviewer(UUID.randomUUID(), "Revisor Name");
        var newest = new ReviewFeedbackResponse.Cycle(UUID.randomUUID(), 2, "REJECTED", "REJECTED",
                "Attach a reliable source", Instant.parse("2026-10-02T10:00:00Z"),
                Instant.parse("2026-10-03T10:20:00Z"), reviewer);
        var previous = new ReviewFeedbackResponse.Cycle(UUID.randomUUID(), 1, "REJECTED", "REJECTED",
                "Correct the date", Instant.parse("2026-09-01T10:00:00Z"),
                Instant.parse("2026-09-02T10:00:00Z"), reviewer);
        when(repository.findCycles(request)).thenReturn(List.of(newest, previous));

        var response = service.get(editor, request);

        assertEquals("REJECTED", response.status());
        assertEquals(4, response.version());
        assertEquals(List.of(newest, previous), response.reviewCycles());
        assertEquals("/api/v1/editor/submissions/" + request + "/review", response._links().get("self").href());
        assertEquals("GET", response._links().get("self").method());
        assertEquals("/api/v1/editor/drafts/" + request, response._links().get("correct").href());
        assertFalse(response._links().containsKey("withdraw"));
        verify(repository).findAssessments(request);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void linksPendingWithdrawalAndWithdrawnDraftConditionally()
    {
        var reviewer = new ReviewFeedbackResponse.Reviewer(UUID.randomUUID(), "Revisor");
        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "NEW_VILLAGE", "PENDING_REVIEW", 3, 1)));
        when(repository.findCycles(request)).thenReturn(List.of(new ReviewFeedbackResponse.Cycle(
                UUID.randomUUID(), 1, "IN_REVIEW", null, null, Instant.now(), null, reviewer)));
        var pending = service.get(editor, request);
        assertEquals("POST", pending._links().get("withdraw").method());
        assertFalse(pending._links().containsKey("draft"));

        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "NEW_VILLAGE", "DRAFT", 4, 1)));
        when(repository.findCycles(request)).thenReturn(List.of(new ReviewFeedbackResponse.Cycle(
                UUID.randomUUID(), 1, "WITHDRAWN", null, null, Instant.now(), null, reviewer)));
        var withdrawn = service.get(editor, request);
        assertEquals("/api/v1/editor/new-village-assignments/" + request,
                withdrawn._links().get("draft").href());
        assertFalse(withdrawn._links().containsKey("withdraw"));
    }

    @Test
    void associatesStoredAssessmentsWithTheirOwnCycleOnly()
    {
        var reviewer = new ReviewFeedbackResponse.Reviewer(UUID.randomUUID(), "Revisor");
        var current = new ReviewFeedbackResponse.Cycle(UUID.randomUUID(), 2, "REJECTED", "REJECTED",
                "New reason", Instant.now(), Instant.now(), null, reviewer, true, List.of());
        var legacy = new ReviewFeedbackResponse.Cycle(UUID.randomUUID(), 1, "REJECTED", "REJECTED",
                "Old reason", Instant.now(), Instant.now(), null, reviewer, false, List.of());
        var json = JsonMapper.builder().build();
        var assessment = new ReviewFeedbackResponse.CitationAssessment(UUID.randomUUID(), UUID.randomUUID(),
                "REJECTED", "Source is unreliable", reviewer.id(), Instant.now(),
                json.readTree("{\"referenceNote\":\"page 12\"}"),
                json.readTree("{\"title\":\"Book\"}"));
        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "REJECTED", 4, 2)));
        when(repository.findCycles(request)).thenReturn(List.of(current, legacy));
        when(repository.findAssessments(request)).thenReturn(List.of(
                new EditorReviewFeedbackRepository.AssessmentRow(current.reviewCycleId(), assessment)));

        var response = service.get(editor, request);

        assertTrue(response.reviewCycles().getFirst().assessmentHistoryComplete());
        assertEquals(List.of(assessment), response.reviewCycles().getFirst().citationAssessments());
        assertFalse(response.reviewCycles().get(1).assessmentHistoryComplete());
        assertTrue(response.reviewCycles().get(1).citationAssessments().isEmpty());
    }

    @Test
    void omitsActionsWhenRequestAndCycleStatesDisagree()
    {
        var reviewer = new ReviewFeedbackResponse.Reviewer(UUID.randomUUID(), "Revisor");
        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "DRAFT", 4, 1)));
        when(repository.findCycles(request)).thenReturn(List.of(new ReviewFeedbackResponse.Cycle(
                UUID.randomUUID(), 1, "REJECTED", "REJECTED", "Reason", Instant.now(), Instant.now(), reviewer)));
        assertEquals(1, service.get(editor, request)._links().size());

        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "PENDING_REVIEW", 4, 1)));
        assertEquals(1, service.get(editor, request)._links().size());
    }

    @Test
    void hidesMissingOrUnownedRequest()
    {
        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.empty());
        assertEquals(404, assertThrows(DraftException.class, () -> service.get(editor, request)).getStatus().value());
        verify(repository, never()).findCycles(any());
        verify(repository, never()).findAssessments(any());
    }

    @Test
    void rejectsRequestWithoutReview()
    {
        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "DRAFT", 0, 0)));
        assertThrows(DraftException.class, () -> service.get(editor, request));
        verify(repository, never()).findCycles(any());
    }

    @Test
    void rejectsMissingOrInconsistentCurrentCycle()
    {
        when(repository.findOwnedRequest(request, editor)).thenReturn(Optional.of(
                new EditorReviewFeedbackRepository.RequestRow(request, "REJECTED", 2, 2)));
        when(repository.findCycles(request)).thenReturn(List.of());
        assertThrows(DraftException.class, () -> service.get(editor, request));
        when(repository.findCycles(request)).thenReturn(List.of(new ReviewFeedbackResponse.Cycle(
                UUID.randomUUID(), 1, "REJECTED", "REJECTED", "reason", Instant.now(), Instant.now(),
                new ReviewFeedbackResponse.Reviewer(UUID.randomUUID(), "Revisor"))));
        assertThrows(DraftException.class, () -> service.get(editor, request));
    }
}
