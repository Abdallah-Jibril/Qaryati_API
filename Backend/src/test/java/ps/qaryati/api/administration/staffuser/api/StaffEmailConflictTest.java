package ps.qaryati.api.administration.staffuser.api;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import ps.qaryati.api.administration.staffuser.application.StaffEmailAlreadyExistsException;
import ps.qaryati.api.shared.error.GlobalExceptionHandler;
import java.sql.SQLException;

import static org.junit.jupiter.api.Assertions.assertEquals;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class StaffEmailConflictTest
{
    @Test
    void concurrentDuplicateEmailReturnsConflict()
    {
        var constraint = new org.hibernate.exception.ConstraintViolationException(
                "duplicate", new SQLException(), "staff_users_email_key"
        );
        var exception = new DataIntegrityViolationException("insert failed", constraint);
        var request = new MockHttpServletRequest("POST", "/api/v1/admin/users");

        var response = new GlobalExceptionHandler().handleDataIntegrityViolation(exception, request);

        assertEquals(409, response.getStatusCode().value());
        assertEquals("QRY-ADMIN-002", response.getBody().errorCode());
    }

    @Test
    void unrelatedConstraintIsNotReportedAsDuplicateEmail()
    {
        var constraint = new org.hibernate.exception.ConstraintViolationException(
                "invalid", new SQLException(), "another_constraint"
        );
        var exception = new DataIntegrityViolationException("insert failed", constraint);
        var request = new MockHttpServletRequest("POST", "/api/v1/admin/users");

        var response = new GlobalExceptionHandler().handleDataIntegrityViolation(exception, request);

        assertEquals(500, response.getStatusCode().value());
    }

    @Test
    void duplicateEmailReturnsConflictProblem() throws Exception
    {
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new DuplicateEmailController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();

        mvc.perform(post("/api/v1/admin/users"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("QRY-ADMIN-002"));
    }

    @RestController
    static class DuplicateEmailController
    {
        @PostMapping("/api/v1/admin/users")
        void create()
        {
            throw new StaffEmailAlreadyExistsException();
        }
    }
}
