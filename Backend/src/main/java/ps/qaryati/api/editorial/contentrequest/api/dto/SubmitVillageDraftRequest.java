package ps.qaryati.api.editorial.contentrequest.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.UUID;

public record SubmitVillageDraftRequest(@NotNull @PositiveOrZero Long expectedVersion,
                                        @NotNull UUID revisorId) {}
