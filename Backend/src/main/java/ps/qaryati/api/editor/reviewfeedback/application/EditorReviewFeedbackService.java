package ps.qaryati.api.editor.reviewfeedback.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editor.reviewfeedback.api.dto.ReviewFeedbackResponse;
import ps.qaryati.api.editor.reviewfeedback.infrastructure.EditorReviewFeedbackRepository;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import ps.qaryati.api.editor.villagedraft.infrastructure.VillageContentRequestRepository;
import ps.qaryati.api.shared.web.ApiLink;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import java.util.stream.Collectors;

/** Reads feedback without changing the request, its cycles, citations, or audit history. */
@Service
@RequiredArgsConstructor
public class EditorReviewFeedbackService
{
    private final EditorReviewFeedbackRepository repository;
    private final VillageContentRequestRepository requests;

    /** Lists submitted requests belonging to the authenticated editor, newest activity first. */
    @Transactional(readOnly = true)
    public ReviewFeedbackResponse.SubmissionPage list(UUID editorId, int page, int size)
    {
        var order = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "updatedAt", "id"));
        var submissions = requests.findByAssignedEditorIdAndCurrentReviewCycleGreaterThan(editorId, 0, order)
                .map(request -> new ReviewFeedbackResponse.Submission(request.getId(), request.getTitle(),
                        request.getStatus(), request.getCurrentReviewCycle(), request.getUpdatedAt(),
                        Map.of("review", new ApiLink(reviewPath(request.getId()), "GET"))));
        return new ReviewFeedbackResponse.SubmissionPage(submissions.getContent(), page, size,
                submissions.getTotalElements(), submissions.getTotalPages());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ReviewFeedbackResponse get(UUID editorId, UUID submissionId)
    {
        var request = repository.findOwnedRequest(submissionId, editorId).orElseThrow(DraftException::notFound);
        if (request.currentReviewCycle() == 0) throw DraftException.notFound();
        List<ReviewFeedbackResponse.Cycle> cycles = repository.findCycles(submissionId);
        if (cycles.isEmpty() || cycles.getFirst().revision() != request.currentReviewCycle())
            throw DraftException.notFound();
        var assessments = repository.findAssessments(submissionId).stream().collect(Collectors.groupingBy(
                EditorReviewFeedbackRepository.AssessmentRow::reviewCycleId,
                Collectors.mapping(EditorReviewFeedbackRepository.AssessmentRow::assessment, Collectors.toList())));
        cycles = cycles.stream().map(cycle -> new ReviewFeedbackResponse.Cycle(cycle.reviewCycleId(),
                cycle.revision(), cycle.status(), cycle.decision(), cycle.reviewComment(), cycle.submittedAt(),
                cycle.reviewedAt(), cycle.withdrawnAt(), cycle.reviewer(), cycle.assessmentHistoryComplete(),
                assessments.getOrDefault(cycle.reviewCycleId(), List.of()))).toList();
        Map<String, ApiLink> links = new HashMap<>();
        links.put("self", new ApiLink(reviewPath(submissionId), "GET"));
        String draft = "NEW_VILLAGE".equals(request.type())
                ? "/api/v1/editor/new-village-assignments/" + submissionId
                : "/api/v1/editor/drafts/" + submissionId;
        if ("REJECTED".equals(request.status()))
            links.put("correct", new ApiLink(draft, "GET"));
        if ("DRAFT".equals(request.status()) && "WITHDRAWN".equals(cycles.getFirst().status()))
            links.put("draft", new ApiLink(draft, "GET"));
        if ("PENDING_REVIEW".equals(request.status()) && "IN_REVIEW".equals(cycles.getFirst().status()))
            links.put("withdraw", new ApiLink("/api/v1/editor/submissions/" + submissionId + "/withdraw", "POST"));
        return new ReviewFeedbackResponse(submissionId, request.status(), request.version(),
                request.currentReviewCycle(), cycles, Map.copyOf(links));
    }

    private static String reviewPath(UUID submissionId)
    {
        return "/api/v1/editor/submissions/" + submissionId + "/review";
    }
}
