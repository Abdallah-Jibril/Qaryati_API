package ps.qaryati.api.editor.villagedraft.api.dto;

import java.util.UUID;

/** Identifies an eligible revisor by staff ID and display name. */
public record EligibleRevisorResponse(UUID id, String fullName) {}
