package ps.qaryati.api.review.reviewcycle.application;

import org.springframework.http.HttpStatus;

public class ReviewCycleException extends RuntimeException
{
    private final HttpStatus status;
    private final String code;

    private ReviewCycleException(HttpStatus status, String code, String message)
    {
        super(message);
        this.status = status;
        this.code = code;
    }

    public static ReviewCycleException forbidden()
    {
        return new ReviewCycleException(HttpStatus.FORBIDDEN, "QRY-REV-001",
                "This review request is assigned to another Revisor.");
    }

    public static ReviewCycleException notFound()
    {
        return new ReviewCycleException(HttpStatus.NOT_FOUND, "QRY-REV-002",
                "No review exists for the provided request ID.");
    }

    public static ReviewCycleException inactive()
    {
        return new ReviewCycleException(HttpStatus.CONFLICT, "QRY-REV-003",
                "The request or its current review cycle is no longer active.");
    }

    public static ReviewCycleException integrityFailure()
    {
        return new ReviewCycleException(HttpStatus.INTERNAL_SERVER_ERROR, "QRY-REV-004",
                "The stored review snapshot failed its integrity check.");
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }
}
