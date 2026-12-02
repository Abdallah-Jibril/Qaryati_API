package ps.qaryati.api.editor.withdrawal.api.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The editor's reason and the version read before requesting withdrawal. */
public record WithdrawSubmissionRequest(
        @NotBlank @Size(max = 2000) String reason,
        @NotNull @Min(0) Long expectedVersion) {}
