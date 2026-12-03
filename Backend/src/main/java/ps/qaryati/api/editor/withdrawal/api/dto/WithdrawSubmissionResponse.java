package ps.qaryati.api.editor.withdrawal.api.dto;

import ps.qaryati.api.shared.web.ApiLink;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/** Confirmation and available navigation after an owned submission is withdrawn. */
public record WithdrawSubmissionResponse(UUID submissionId, String status, long version,
                                         UUID reviewCycleId, Instant withdrawnAt,
                                         Map<String, ApiLink> _links) {}
