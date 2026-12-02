package ps.qaryati.api.editor.reviewfeedback.api.dto;

import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import tools.jackson.databind.JsonNode;

/** Current decision and preserved review history for an editor submission. */
public record ReviewFeedbackResponse(UUID submissionId, String status, long version, int currentReviewCycle,
                                     List<Cycle> reviewCycles, Map<String, ApiLink> _links)
{
    public record Cycle(UUID reviewCycleId, int revision, String status, String decision,
                        String reviewComment, Instant submittedAt, Instant reviewedAt,
                        Instant withdrawnAt, Reviewer reviewer, boolean assessmentHistoryComplete,
                        List<CitationAssessment> citationAssessments)
    {
        public Cycle
        {
            citationAssessments = List.copyOf(citationAssessments);
        }

        public Cycle(UUID reviewCycleId, int revision, String status, String decision,
                     String reviewComment, Instant submittedAt, Instant reviewedAt, Reviewer reviewer)
        {
            this(reviewCycleId, revision, status, decision, reviewComment, submittedAt, reviewedAt,
                    null, reviewer, false, List.of());
        }

    }

    public record Reviewer(UUID id, String fullName) {}

    public record CitationAssessment(UUID citationId, UUID sourceId, String evidenceStatus,
                                     String assessmentNote, UUID assessedBy, Instant assessedAt,
                                     JsonNode citationSnapshot, JsonNode sourceSnapshot) {}
}
