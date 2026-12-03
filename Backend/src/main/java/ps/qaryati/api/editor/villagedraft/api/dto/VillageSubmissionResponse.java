package ps.qaryati.api.editor.villagedraft.api.dto;

import java.time.Instant;
import java.util.UUID;

/** Identifies the submitted draft and reports its new status, version, and submission time. */
public record VillageSubmissionResponse(UUID submissionId, String status, long version, Instant submittedAt) {}
