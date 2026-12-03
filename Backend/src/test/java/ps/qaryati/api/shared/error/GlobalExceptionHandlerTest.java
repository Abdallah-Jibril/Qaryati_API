package ps.qaryati.api.shared.error;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Min;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.sql.SQLException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private final Validator validator =
            Validation.buildDefaultValidatorFactory().getValidator();

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @ParameterizedTest
    @CsvSource({
            "staff_users_email_key,409,QRY-ADMIN-002,staff-email-already-exists",
            "uq_content_requests_editor_village_draft,409,QRY-EDT-DUPLICATE,editor-draft",
            "uq_content_changes_unapplied_field,409,QRY-EDT-DUPLICATE,editor-draft",
            "uq_source_citations_reference,409,QRY-EDT-DUPLICATE,editor-draft",
            "unknown_constraint,500,QRY-SYS-001,internal-server-error",
            ",500,QRY-SYS-001,internal-server-error"
    })
    void routesNestedIntegrityFailuresThroughSingleHandler(
            String constraintName, int expectedStatus, String code, String problemType) throws Exception {
        var constraint = new org.hibernate.exception.ConstraintViolationException(
                "constraint failure", new SQLException(), constraintName);
        var exception = new DataIntegrityViolationException("insert failed",
                new RuntimeException("nested cause", constraint));
        var mvc = MockMvcBuilders.standaloneSetup(new IntegrityFailureController(exception))
                .setControllerAdvice(handler).build();

        mvc.perform(get("/integrity-test"))
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.status").value(expectedStatus))
                .andExpect(jsonPath("$.errorCode").value(code))
                .andExpect(jsonPath("$.type").value("https://api.qaryati.ps/problems/" + problemType));
    }

    @RestController
    static class IntegrityFailureController {
        private final DataIntegrityViolationException exception;

        IntegrityFailureController(DataIntegrityViolationException exception) {
            this.exception = exception;
        }

        @GetMapping("/integrity-test")
        void fail() {
            throw exception;
        }
    }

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
