package ps.qaryati.api.shared.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.reference.source.application.DuplicateSourceException;
import ps.qaryati.api.reference.source.application.SourceNotFoundException;
import ps.qaryati.api.security.authentication.application.AccountLockedException;
import ps.qaryati.api.security.authentication.application.AccountNotActiveException;
import ps.qaryati.api.security.authentication.application.InvalidCredentialsException;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.net.URI;
import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private static final URI VALIDATION_ERROR_TYPE =
            URI.create("https://api.qaryati.ps/problems/validation-error");

    private static final URI INVALID_CREDENTIALS_TYPE =
            URI.create("https://api.qaryati.ps/problems/invalid-credentials");

    private static final URI ACCOUNT_LOCKED_TYPE =
            URI.create("https://api.qaryati.ps/problems/account-locked");

    private static final URI ACCOUNT_NOT_ACTIVE_TYPE =
            URI.create("https://api.qaryati.ps/problems/account-not-active");

    private static final URI SOURCE_NOT_FOUND_TYPE =
            URI.create("https://api.qaryati.ps/problems/source-not-found");

    private static final URI DUPLICATE_SOURCE_TYPE =
            URI.create("https://api.qaryati.ps/problems/duplicate-source");

    private static final URI INTERNAL_SERVER_ERROR_TYPE =
            URI.create("https://api.qaryati.ps/problems/internal-server-error");

    private static final URI SERVICE_UNAVAILABLE_TYPE =
            URI.create("https://api.qaryati.ps/problems/service-unavailable");

    private static final URI NOT_FOUND_TYPE =
            URI.create("https://api.qaryati.ps/problems/not-found");


    // =========================================================
    // 1. Request Body Validation
    // =========================================================

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<QaryatiProblem> handleValidationException(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {

        List<FieldViolation> fieldErrors = exception.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> new FieldViolation(
                        error.getField(),
                        error.getDefaultMessage(),
                        error.getCode()
                ))
                .toList();

        return createProblem(
                HttpStatus.BAD_REQUEST,
                VALIDATION_ERROR_TYPE,
                "Request validation failed.",
                "QRY-VAL-001",
                exception,
                request,
                fieldErrors
        );
    }


    // =========================================================
    // 2. Request Parameter Validation
    // =========================================================

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<QaryatiProblem> handleConstraintViolation(
            ConstraintViolationException exception,
            HttpServletRequest request
    ) {

        List<FieldViolation> fieldErrors = exception.getConstraintViolations()
                .stream()
                .map(violation -> new FieldViolation(
                        violation.getPropertyPath().toString(),
                        violation.getMessage(),
                        violation.getConstraintDescriptor()
                                .getAnnotation()
                                .annotationType()
                                .getSimpleName()
                ))
                .toList();

        return createProblem(
                HttpStatus.BAD_REQUEST,
                VALIDATION_ERROR_TYPE,
                "Request validation failed.",
                "QRY-VAL-001",
                exception,
                request,
                fieldErrors
        );
    }


    // =========================================================
    // 3. Invalid Credentials
    // =========================================================

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<QaryatiProblem> handleInvalidCredentials(
            InvalidCredentialsException exception,
            HttpServletRequest request
    ) {

        return createProblem(
                HttpStatus.UNAUTHORIZED,
                INVALID_CREDENTIALS_TYPE,
                "Invalid email or password.",
                "QRY-AUTH-001",
                exception,
                request
        );
    }


    // =========================================================
    // 4. Account Locked
    // =========================================================

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<QaryatiProblem> handleAccountLocked(
            AccountLockedException exception,
            HttpServletRequest request
    ) {

        return createProblem(
                HttpStatus.LOCKED,
                ACCOUNT_LOCKED_TYPE,
                "This account is locked. Reset the password to regain access.",
                "QRY-AUTH-002",
                exception,
                request
        );
    }


    // =========================================================
    // 5. Account Not Active
    // =========================================================

    @ExceptionHandler(AccountNotActiveException.class)
    public ResponseEntity<QaryatiProblem> handleAccountNotActive(
            AccountNotActiveException exception,
            HttpServletRequest request
    ) {

        return createProblem(
                HttpStatus.FORBIDDEN,
                ACCOUNT_NOT_ACTIVE_TYPE,
                "This staff account is not active.",
                "QRY-AUTH-003",
                exception,
                request
        );
    }

    @ExceptionHandler(SourceNotFoundException.class)
    public ResponseEntity<QaryatiProblem> handleSourceNotFound(
            SourceNotFoundException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.NOT_FOUND,
                SOURCE_NOT_FOUND_TYPE,
                "Source not found.",
                "QRY-REF-001",
                exception,
                request
        );
    }

    @ExceptionHandler(DuplicateSourceException.class)
    public ResponseEntity<QaryatiProblem> handleDuplicateSource(
            DuplicateSourceException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.CONFLICT,
                DUPLICATE_SOURCE_TYPE,
                "Source already exists.",
                "QRY-REF-002",
                exception,
                request
        );
    }

    // =========================================================
    // 6. Service Unavailable
    // =========================================================

    @ExceptionHandler({
            DataAccessResourceFailureException.class,
            CannotCreateTransactionException.class
    })
    public ResponseEntity<QaryatiProblem> handleServiceUnavailable(
            Exception exception,
            HttpServletRequest request
    ) {

        return createProblem(
                HttpStatus.SERVICE_UNAVAILABLE,
                SERVICE_UNAVAILABLE_TYPE,
                "The requested service is temporarily unavailable.",
                "QRY-SVC-001",
                exception,
                request
        );
    }


    // =========================================================
    // 7. Response Status Exceptions
    // =========================================================

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<QaryatiProblem> handleResponseStatusException(
            ResponseStatusException exception,
            HttpServletRequest request
    ) {

        if (exception.getStatusCode().value() == 404) {

            return createProblem(
                    HttpStatus.NOT_FOUND,
                    NOT_FOUND_TYPE,
                    "The requested resource was not found.",
                    "QRY-RES-001",
                    exception,
                    request
            );
        }

        return handleUnexpectedException(exception, request);
    }


    // =========================================================
    // 8. Unexpected Exceptions
    // =========================================================

    @ExceptionHandler(Exception.class)
    public ResponseEntity<QaryatiProblem> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    ) {

        return createProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                INTERNAL_SERVER_ERROR_TYPE,
                "An unexpected error occurred while processing the request.",
                "QRY-SYS-001",
                exception,
                request
        );
    }


    // =========================================================
    // 9. Create Problem (Without Field Errors)
    // =========================================================

    private ResponseEntity<QaryatiProblem> createProblem(
            HttpStatus status,
            URI type,
            String detail,
            String errorCode,
            Exception exception,
            HttpServletRequest request
    ) {

        return createProblem(
                status,
                type,
                detail,
                errorCode,
                exception,
                request,
                List.of()
        );
    }


    // =========================================================
    // 10. Create Problem (With Field Errors)
    // =========================================================

    private ResponseEntity<QaryatiProblem> createProblem(
            HttpStatus status,
            URI type,
            String detail,
            String errorCode,
            Exception exception,
            HttpServletRequest request,
            List<FieldViolation> fieldErrors
    ) {

        String correlationId =
                CorrelationIdFilter.getCorrelationId(request);

        LOGGER.error(
                "Request failed: errorCode={}, correlationId={}, method={}, path={}",
                errorCode,
                correlationId,
                request.getMethod(),
                request.getRequestURI(),
                exception
        );

        QaryatiProblem problem = new QaryatiProblem(
                type,
                status.getReasonPhrase(),
                status.value(),
                detail,
                URI.create(request.getRequestURI()),
                errorCode,
                Instant.now(),
                correlationId,
                fieldErrors
        );

        return ResponseEntity
                .status(status)
                .body(problem);
    }
}
