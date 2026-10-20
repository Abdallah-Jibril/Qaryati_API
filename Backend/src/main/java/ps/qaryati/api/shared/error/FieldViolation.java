package ps.qaryati.api.shared.error;

public record FieldViolation(
        String field,
        String message,
        String code
)
{
}