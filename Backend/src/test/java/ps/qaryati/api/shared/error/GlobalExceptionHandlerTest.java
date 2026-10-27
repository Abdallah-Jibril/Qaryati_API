package ps.qaryati.api.shared.error;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Min;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void shouldReturnBadRequestForConstraintViolation() {

        TestParameters parameters = new TestParameters(0);

        Set<ConstraintViolation<TestParameters>> violations =
                validator.validate(parameters);

        assertFalse(violations.isEmpty());

        ConstraintViolationException exception =
                new ConstraintViolationException(
                        "Invalid request parameters",
                        violations
                );

        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/api/v1/geography/villages");

        ResponseEntity<QaryatiProblem> response =
                handler.handleConstraintViolation(exception, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());

        QaryatiProblem problem = response.getBody();

        assertNotNull(problem);
        assertEquals("QRY-VAL-001", problem.errorCode());

        assertNotNull(problem.fieldErrors());
        assertEquals(1, problem.fieldErrors().size());

        FieldViolation violation = problem.fieldErrors().getFirst();

        assertEquals("page", violation.field());
        assertEquals("Min", violation.code());
    }

    private record TestParameters(
            @Min(1) int page
    ) {
    }
}