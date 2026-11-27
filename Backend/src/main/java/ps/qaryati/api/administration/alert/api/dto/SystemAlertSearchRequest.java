package ps.qaryati.api.administration.alert.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import ps.qaryati.api.administration.alert.domain.SystemAlert;

import java.util.UUID;

public record SystemAlertSearchRequest(
        SystemAlert.Type type,
        SystemAlert.Status status,
        UUID userId,
        @Min(0) @Max(10000) Integer page,
        @Min(1) @Max(100) Integer size
)
{
    public SystemAlertSearchRequest
    {
        page = page == null ? 0 : page;
        size = size == null ? 20 : size;
    }
}
