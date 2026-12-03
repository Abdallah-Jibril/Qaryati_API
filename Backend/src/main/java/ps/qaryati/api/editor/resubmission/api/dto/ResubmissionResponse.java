package ps.qaryati.api.editor.resubmission.api.dto;

import java.time.Instant;
import java.util.UUID;

/** Outcome of resubmitting the original content request for another review cycle. */
public record ResubmissionResponse(UUID submissionId, String status, int revision,
                                   long version, Instant submittedAt) {}
