package ps.qaryati.api.shared.error;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.server.ResponseStatusException;

import ps.qaryati.api.administration.alert.application.SystemAlertNotFoundException;
import ps.qaryati.api.administration.alert.domain.SystemAlertStatusConflictException;
import ps.qaryati.api.administration.staffuser.application.StaffAccountNotLockedException;
import ps.qaryati.api.administration.staffuser.application.StaffAccountStatusConflictException;
import ps.qaryati.api.administration.staffuser.application.StaffEmailAlreadyExistsException;
import ps.qaryati.api.administration.staffuser.application.StaffRoleChangeConflictException;
import ps.qaryati.api.administration.staffuser.application.StaffUserNotFoundException;
import ps.qaryati.api.administration.villagesuggestion.application.NewVillageSuggestionReviewException;
import ps.qaryati.api.audit.application.AuditLogExportTooLargeException;
import ps.qaryati.api.editorial.contentrequest.application.DraftException;
import ps.qaryati.api.administration.village.application.VillageAdministrativeStatusException;
import ps.qaryati.api.geography.village.application.VillageLocationUnavailableException;
import ps.qaryati.api.reference.source.application.DuplicateSourceException;
import ps.qaryati.api.reference.source.application.SourceNotFoundException;
import ps.qaryati.api.reference.citationassessment.application.CitationAssessmentAuthorizationException;
import ps.qaryati.api.reference.citationassessment.application.CitationAssessmentNotFoundException;
import ps.qaryati.api.reference.citationassessment.application.CitationAssessmentStateException;
import ps.qaryati.api.review.reviewcycle.application.ReviewCycleException;
import ps.qaryati.api.security.authentication.application.AccountLockedException;
import ps.qaryati.api.security.authentication.application.AccountNotActiveException;
import ps.qaryati.api.security.authentication.application.InvalidCredentialsException;
import ps.qaryati.api.security.authentication.application.InvalidPasswordResetCodeException;
import ps.qaryati.api.security.authentication.application.PasswordConfirmationMismatchException;
import ps.qaryati.api.security.authentication.application.PasswordTooLongException;
import ps.qaryati.api.shared.web.CorrelationIdFilter;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestControllerAdvice
public class GlobalExceptionHandler
{
    @ExceptionHandler(ReviewCycleException.class)
    public ResponseEntity<QaryatiProblem> handleReviewCycle(
            ReviewCycleException exception, HttpServletRequest request)
    {
        return createProblem(exception.getStatus(),
                URI.create("https://api.qaryati.ps/problems/review-cycle"),
                exception.getMessage(), exception.getCode(), exception, request);
    }

    private static final URI CITATION_ASSESSMENT_TYPE =
            URI.create("https://api.qaryati.ps/problems/citation-assessment");

    @ExceptionHandler(CitationAssessmentNotFoundException.class)
    public ResponseEntity<QaryatiProblem> handleCitationAssessmentNotFound(
            CitationAssessmentNotFoundException exception, HttpServletRequest request)
    {
        return createProblem(HttpStatus.NOT_FOUND, CITATION_ASSESSMENT_TYPE,
                "Citation not found.", "QRY-REF-003", exception, request);
    }

    @ExceptionHandler(CitationAssessmentStateException.class)
    public ResponseEntity<QaryatiProblem> handleCitationAssessmentState(
            CitationAssessmentStateException exception, HttpServletRequest request)
    {
        return createProblem(exception.getStatus(), CITATION_ASSESSMENT_TYPE,
                exception.getMessage(), exception.getCode(), exception, request);
    }

    @ExceptionHandler(CitationAssessmentAuthorizationException.class)
    public ResponseEntity<QaryatiProblem> handleCitationAssessmentAuthorization(
            CitationAssessmentAuthorizationException exception, HttpServletRequest request)
    {
        return createProblem(HttpStatus.FORBIDDEN, CITATION_ASSESSMENT_TYPE,
                exception.getMessage(), "QRY-REF-008", exception, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<QaryatiProblem> handleAccessDenied(
            AccessDeniedException exception, HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.FORBIDDEN,
                URI.create(SecurityProblemHandler.ACCESS_DENIED_TYPE),
                SecurityProblemHandler.ACCESS_DENIED_DETAIL,
                SecurityProblemHandler.ACCESS_DENIED_CODE,
                exception,
                request
        );
    }

    @ExceptionHandler(DraftException.class)
    public ResponseEntity<QaryatiProblem> handleDraft(
            DraftException exception,
            HttpServletRequest request)
    {
        return createProblem(exception.getStatus(),
                URI.create("https://api.qaryati.ps/problems/editor-draft"),
                exception.getMessage(), exception.getCode(), exception, request, exception.getViolations());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ResponseEntity<QaryatiProblem> handleOptimisticLock(
            ObjectOptimisticLockingFailureException exception, HttpServletRequest request)
    {
        return handleDraft(DraftException.conflict("QRY-EDT-STALE-VERSION"), request);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<QaryatiProblem> handleMalformedRequest(Exception exception, HttpServletRequest request)
    {
        return createProblem(HttpStatus.BAD_REQUEST, VALIDATION_ERROR_TYPE,
                "The request body or required parameters are invalid.", VALIDATION_ERROR_CODE, exception, request);
    }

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

    private static final URI STAFF_USER_NOT_FOUND_TYPE =
            URI.create("https://api.qaryati.ps/problems/staff-user-not-found");

    private static final URI STAFF_EMAIL_ALREADY_EXISTS_TYPE =
            URI.create("https://api.qaryati.ps/problems/staff-email-already-exists");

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

    public static final String VALIDATION_ERROR_CODE = "QRY-VAL-001";
    private static final String VALIDATION_ERROR_DETAIL = "Request validation failed.";

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<QaryatiProblem> handleUnsupportedContentType(
            HttpMediaTypeNotSupportedException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                VALIDATION_ERROR_TYPE,
                "The request Content-Type is not supported by this endpoint.",
                VALIDATION_ERROR_CODE,
                exception,
                request
        );
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<QaryatiProblem> handleValidationException(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    )
    {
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
                VALIDATION_ERROR_DETAIL,
                VALIDATION_ERROR_CODE,
                exception,
                request,
                fieldErrors
        );
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<QaryatiProblem> handleConstraintViolation(
            ConstraintViolationException exception,
            HttpServletRequest request
    )
    {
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
                VALIDATION_ERROR_DETAIL,
                VALIDATION_ERROR_CODE,
                exception,
                request,
                fieldErrors
        );
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<QaryatiProblem> handleTypeMismatch(
            MethodArgumentTypeMismatchException exception,
            HttpServletRequest request
    )
    {
        String detail = "The provided parameter has an invalid value.";

        if ("userId".equals(exception.getName())
                && UUID.class.equals(exception.getRequiredType()))
        {
            detail = "The provided user ID is not a valid UUID.";
        }

        return createProblem(
                HttpStatus.BAD_REQUEST,
                VALIDATION_ERROR_TYPE,
                detail,
                VALIDATION_ERROR_CODE,
                exception,
                request
        );
    }

    @ExceptionHandler(InvalidPasswordResetCodeException.class)
    public ResponseEntity<QaryatiProblem> handleInvalidPasswordResetCode(
            InvalidPasswordResetCodeException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.BAD_REQUEST,
                URI.create("https://api.qaryati.ps/problems/invalid-reset-code"),
                "The verification code is invalid or no longer usable.",
                "QRY-AUTH-006",
                exception,
                request
        );
    }

    @ExceptionHandler(PasswordTooLongException.class)
    public ResponseEntity<QaryatiProblem> handlePasswordTooLong(
            PasswordTooLongException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.BAD_REQUEST,
                VALIDATION_ERROR_TYPE,
                VALIDATION_ERROR_DETAIL,
                VALIDATION_ERROR_CODE,
                exception,
                request,
                List.of(new FieldViolation(
                        "newPassword",
                        "Password must not exceed 72 UTF-8 bytes.",
                        "PasswordTooLong"
                ))
        );
    }

    @ExceptionHandler(PasswordConfirmationMismatchException.class)
    public ResponseEntity<QaryatiProblem> handlePasswordConfirmationMismatch(
            PasswordConfirmationMismatchException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.BAD_REQUEST,
                VALIDATION_ERROR_TYPE,
                VALIDATION_ERROR_DETAIL,
                VALIDATION_ERROR_CODE,
                exception,
                request,
                List.of(
                        new FieldViolation(
                                "confirmPassword",
                                "Password confirmation does not match.",
                                "PasswordMismatch"
                        )
                )
        );
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<QaryatiProblem> handleInvalidCredentials(
            InvalidCredentialsException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.UNAUTHORIZED,
                INVALID_CREDENTIALS_TYPE,
                "Invalid email or password.",
                "QRY-AUTH-001",
                exception,
                request
        );
    }

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<QaryatiProblem> handleAccountLocked(
            AccountLockedException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.LOCKED,
                ACCOUNT_LOCKED_TYPE,
                "This account is locked. Reset the password to regain access.",
                "QRY-AUTH-002",
                exception,
                request
        );
    }

    @ExceptionHandler(AccountNotActiveException.class)
    public ResponseEntity<QaryatiProblem> handleAccountNotActive(
            AccountNotActiveException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.FORBIDDEN,
                ACCOUNT_NOT_ACTIVE_TYPE,
                "This staff account is not active.",
                "QRY-AUTH-003",
                exception,
                request
        );
    }

    @ExceptionHandler(StaffUserNotFoundException.class)
    public ResponseEntity<QaryatiProblem> handleStaffUserNotFound(
            StaffUserNotFoundException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.NOT_FOUND,
                STAFF_USER_NOT_FOUND_TYPE,
                "No staff user exists with the provided user ID.",
                "QRY-ADMIN-001",
                exception,
                request
        );
    }

    @ExceptionHandler(StaffEmailAlreadyExistsException.class)
    public ResponseEntity<QaryatiProblem> handleStaffEmailAlreadyExists(
            StaffEmailAlreadyExistsException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.CONFLICT,
                STAFF_EMAIL_ALREADY_EXISTS_TYPE,
                "A staff account with the provided email address already exists.",
                "QRY-ADMIN-002",
                exception,
                request
        );
    }

    @ExceptionHandler(StaffAccountNotLockedException.class)
    public ResponseEntity<QaryatiProblem> handleStaffAccountNotLocked(
            StaffAccountNotLockedException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.CONFLICT,
                URI.create("https://api.qaryati.ps/problems/staff-account-not-locked"),
                "The staff account is not locked.",
                "QRY-ADMIN-006",
                exception,
                request
        );
    }

    @ExceptionHandler(StaffAccountStatusConflictException.class)
    public ResponseEntity<QaryatiProblem> handleStaffAccountStatusConflict(
            StaffAccountStatusConflictException exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.CONFLICT,
                URI.create("https://api.qaryati.ps/problems/staff-account-status-conflict"),
                "Status changes for administrator accounts are not allowed through this endpoint.",
                "QRY-ADMIN-003",
                exception,
                request
        );
    }

    @ExceptionHandler(StaffRoleChangeConflictException.class)
    public ResponseEntity<QaryatiProblem> handleStaffRoleChangeConflict(
            StaffRoleChangeConflictException exception, HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.CONFLICT,
                URI.create("https://api.qaryati.ps/problems/staff-role-change-conflict"),
                exception.getMessage(),
                exception.getErrorCode(),
                exception,
                request
        );
    }

    @ExceptionHandler(SystemAlertNotFoundException.class)
    public ResponseEntity<QaryatiProblem> handleSystemAlertNotFound(
            SystemAlertNotFoundException exception, HttpServletRequest request)
    {
        return createProblem(HttpStatus.NOT_FOUND,
                URI.create("https://api.qaryati.ps/problems/system-alert-not-found"),
                "No system alert exists with the provided alert ID.",
                "QRY-ALERT-001", exception, request);
    }

    @ExceptionHandler(SystemAlertStatusConflictException.class)
    public ResponseEntity<QaryatiProblem> handleSystemAlertStatusConflict(
            SystemAlertStatusConflictException exception, HttpServletRequest request)
    {
        return createProblem(HttpStatus.CONFLICT,
                URI.create("https://api.qaryati.ps/problems/system-alert-status-conflict"),
                "The requested status transition is not allowed for this alert.",
                "QRY-ALERT-002", exception, request);
    }

    @ExceptionHandler(NewVillageSuggestionReviewException.class)
    public ResponseEntity<QaryatiProblem> handleNewVillageSuggestionReview(
            NewVillageSuggestionReviewException exception, HttpServletRequest request)
    {
        return createProblem(exception.getStatus(),
                URI.create("https://api.qaryati.ps/problems/new-village-suggestion-review"),
                exception.getMessage(), exception.getErrorCode(), exception, request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<QaryatiProblem> handleDataIntegrityViolation(
            DataIntegrityViolationException exception,
            HttpServletRequest request
    )
    {
        Throwable cause = exception;

        while (cause != null)
        {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException constraint)
            {
                String name = constraint.getConstraintName();
                if ("staff_users_email_key".equals(name))
                    return handleStaffEmailAlreadyExists(new StaffEmailAlreadyExistsException(), request);
                if ("uq_content_requests_editor_village_draft".equals(name)
                        || "uq_content_changes_unapplied_field".equals(name)
                        || "uq_source_citations_reference".equals(name))
                    return handleDraft(DraftException.conflict("QRY-EDT-DUPLICATE"), request);
            }

            cause = cause.getCause();
        }

        return handleUnexpectedException(exception, request);
    }

    @ExceptionHandler(VillageAdministrativeStatusException.class)
    public ResponseEntity<QaryatiProblem> handleVillageAdministrativeStatus(
            VillageAdministrativeStatusException exception, HttpServletRequest request)
    {
        return createProblem(exception.getStatus(),
                URI.create("https://api.qaryati.ps/problems/village-administrative-status"),
                exception.getMessage(), exception.getErrorCode(), exception, request);
    }

    @ExceptionHandler(VillageLocationUnavailableException.class)
    public ResponseEntity<QaryatiProblem> handleVillageLocationUnavailable(
            VillageLocationUnavailableException exception, HttpServletRequest request)
    {
        return createProblem(HttpStatus.CONFLICT,
                URI.create("https://api.qaryati.ps/problems/village-location-unavailable"),
                exception.getMessage(), "QRY-VIL-004", exception, request);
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

    @ExceptionHandler({
            DataAccessResourceFailureException.class,
            CannotCreateTransactionException.class
    })
    public ResponseEntity<QaryatiProblem> handleServiceUnavailable(
            Exception exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.SERVICE_UNAVAILABLE,
                SERVICE_UNAVAILABLE_TYPE,
                "The requested service is temporarily unavailable.",
                "QRY-SVC-001",
                exception,
                request
        );
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<QaryatiProblem> handleResponseStatusException(
            ResponseStatusException exception,
            HttpServletRequest request
    )
    {
        if (exception.getStatusCode().value() == 404)
        {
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

    @ExceptionHandler(AuditLogExportTooLargeException.class)
    public ResponseEntity<QaryatiProblem> handleAuditLogExportTooLarge(
            AuditLogExportTooLargeException exception, HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.CONTENT_TOO_LARGE,
                URI.create("https://api.qaryati.ps/problems/audit-export-too-large"),
                exception.getMessage(),
                "QRY-AUD-001",
                exception,
                request
        );
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<QaryatiProblem> handleUnexpectedException(
            Exception exception,
            HttpServletRequest request
    )
    {
        return createProblem(
                HttpStatus.INTERNAL_SERVER_ERROR,
                INTERNAL_SERVER_ERROR_TYPE,
                "An unexpected error occurred while processing the request.",
                "QRY-SYS-001",
                exception,
                request
        );
    }

    private ResponseEntity<QaryatiProblem> createProblem(
            HttpStatus status,
            URI type,
            String detail,
            String errorCode,
            Exception exception,
            HttpServletRequest request
    )
    {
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

    private ResponseEntity<QaryatiProblem> createProblem(
            HttpStatus status,
            URI type,
            String detail,
            String errorCode,
            Exception exception,
            HttpServletRequest request,
            List<FieldViolation> fieldErrors
    )
    {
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
                .contentType(MediaType.APPLICATION_JSON)
                .body(problem);
    }
}
