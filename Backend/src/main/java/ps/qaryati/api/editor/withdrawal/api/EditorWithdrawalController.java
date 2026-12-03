package ps.qaryati.api.editor.withdrawal.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.editor.withdrawal.api.dto.WithdrawSubmissionRequest;
import ps.qaryati.api.editor.withdrawal.api.dto.WithdrawSubmissionResponse;
import ps.qaryati.api.editor.withdrawal.application.EditorWithdrawalService;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.util.UUID;

import static ps.qaryati.api.editor.EditorIdentity.owner;

/** Withdraws an editor's still pending review without deleting its history. */
@RestController
@RequestMapping(value = "/api/v1/editor/submissions", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class EditorWithdrawalController
{
    private final EditorWithdrawalService withdrawals;

    @PostMapping("/{submissionId}/withdraw")
    public WithdrawSubmissionResponse withdraw(@AuthenticationPrincipal Jwt jwt,
                                               @PathVariable UUID submissionId,
                                               @Valid @RequestBody WithdrawSubmissionRequest body,
                                               HttpServletRequest request)
    {
        return withdrawals.withdraw(owner(jwt), submissionId, body.reason(), body.expectedVersion(),
                CorrelationIdFilter.getCorrelationId(request));
    }
}
