package ps.qaryati.api.editor.villagedraft.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

/** Selects the revisor and supplies the draft version for the concurrent-edit check. */
public record SubmitVillageDraftRequest(@NotNull @PositiveOrZero Long expectedVersion,
                                        @NotNull UUID revisorId) {}
