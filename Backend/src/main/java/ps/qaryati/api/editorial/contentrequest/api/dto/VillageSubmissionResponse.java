package ps.qaryati.api.editorial.contentrequest.api.dto;

import java.time.Instant;
import java.util.UUID;

public record VillageSubmissionResponse(UUID submissionId, String status, long version, Instant submittedAt) {}
