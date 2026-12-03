package ps.qaryati.api.editor.withdrawal.application;

import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.audit.application.AuditLogWriter;
import ps.qaryati.api.audit.domain.AuditContext;
import ps.qaryati.api.audit.domain.AuditEvent;
import ps.qaryati.api.editor.villagedraft.application.DraftException;
import ps.qaryati.api.editor.withdrawal.api.dto.WithdrawSubmissionResponse;
import ps.qaryati.api.editor.withdrawal.infrastructure.WithdrawalRepository;
import ps.qaryati.api.shared.web.ApiLink;
import ps.qaryati.api.reference.source.infrastructure.CitationAssessmentHistoryRepository;

import java.time.Instant;
import java.sql.SQLException;
import java.util.Map;
import java.util.UUID;

/** Atomically returns an undecided submission to draft and preserves its review cycle. */
@Service
@RequiredArgsConstructor
public class EditorWithdrawalService
{
    private static final String CANNOT_WITHDRAW = "QRY-EDT-CANNOT-WITHDRAW";
    private final WithdrawalRepository repository;
    private final AuditLogWriter audit;
    private final CitationAssessmentHistoryRepository assessmentHistory;

    @Transactional
    public WithdrawSubmissionResponse withdraw(UUID editorId, UUID submissionId, String reason,
                                               long expectedVersion, String correlationId)
    {
        var submission = repository.lockSubmission(submissionId).orElseThrow(DraftException::notFound);
        if (!editorId.equals(submission.editorId())) throw DraftException.notFound();
        if (submission.version() != expectedVersion)
            throw DraftException.conflict("QRY-EDT-STALE-VERSION");
        if (!"PENDING_REVIEW".equals(submission.status()) || submission.cycleNumber() < 1)
            throw DraftException.conflict(CANNOT_WITHDRAW);
        var cycle = repository.lockCycle(submissionId, submission.cycleNumber())
                .orElseThrow(() -> DraftException.conflict(CANNOT_WITHDRAW));
        if (!"IN_REVIEW".equals(cycle.status()) || cycle.decision() != null || cycle.decidedAt() != null)
            throw DraftException.conflict(CANNOT_WITHDRAW);
        if (!assessmentHistory.canReplaceCurrentAssessments(submissionId, submission.cycleNumber()))
            throw DraftException.conflict("QRY-EDT-ASSESSMENT-HISTORY-REQUIRES-PRESERVATION");
        assessmentHistory.resetCurrentAssessments(submissionId);

        Instant when = Instant.now();
        int updated;
        try
        {
            updated = repository.withdrawSubmission(submission);
        }
        catch (DataIntegrityViolationException exception)
        {
            if (duplicateDraft(exception))
                throw DraftException.conflict("QRY-EDT-DRAFT-ALREADY-EXISTS");
            throw exception;
        }
        if (updated != 1 || repository.withdrawCycle(cycle.id(), when) != 1)
            throw DraftException.conflict(CANNOT_WITHDRAW);

        audit.write(new AuditContext(editorId, submission.villageId(), submissionId, correlationId),
                new AuditEvent("CONTENT_REQUEST_WITHDRAWN", "VILLAGE_CONTENT_REQUEST", submissionId, "WITHDRAWN"),
                Map.of("status", submission.status(), "version", submission.version(), "reviewCycleId", cycle.id()),
                Map.of("status", "DRAFT", "version", submission.version() + 1,
                        "reviewCycleId", cycle.id(), "reason", reason, "withdrawnAt", when));

        String base = "/api/v1/editor/submissions/" + submissionId;
        String draft = "NEW_VILLAGE".equals(submission.type())
                ? "/api/v1/editor/new-village-assignments/" + submissionId
                : "/api/v1/editor/drafts/" + submissionId;
        return new WithdrawSubmissionResponse(submissionId, "DRAFT", submission.version() + 1,
                cycle.id(), when, Map.of("draft", new ApiLink(draft, "GET"),
                "review", new ApiLink(base + "/review", "GET")));
    }

    private static boolean duplicateDraft(DataIntegrityViolationException exception)
    {
        for (Throwable cause = exception; cause != null; cause = cause.getCause())
            if (cause instanceof SQLException sql && "23505".equals(sql.getSQLState())
                    && sql.getMessage() != null
                    && sql.getMessage().contains("uq_content_requests_editor_village_draft")) return true;
        return false;
    }
}
