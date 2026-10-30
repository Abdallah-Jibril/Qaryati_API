package ps.qaryati.api.administration.staffuser.application;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.administration.staffuser.infrastructure.StaffUserSearchRepository;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StaffUserDetailsServiceTest
{
    @Test
    void returnsStoredCountOnlyForEditors()
    {
        for (StaffRole role : StaffRole.values())
        {
            UUID id = UUID.randomUUID();
            StaffUser user = new StaffUser(UUID.randomUUID(), "Example User",
                    "user@example.com", "example-hash", role);
            ReflectionTestUtils.setField(user, "id", id);
            ReflectionTestUtils.setField(user, "rejectedSubmissionCount", 4);
            StaffUserSearchRepository repository = mock(StaffUserSearchRepository.class);
            when(repository.findById(id)).thenReturn(Optional.of(user));

            var result = new StaffUserQueryService(repository).getStaffUserDetails(id);

            assertEquals(id, result.id());
            assertEquals("user@example.com", result.email());
            if (role == StaffRole.EDITOR)
            {
                assertEquals(4, result.returnedWorkCount());
            }
            else
            {
                assertNull(result.returnedWorkCount());
            }
        }
    }

    @Test
    void throwsWhenUserDoesNotExist()
    {
        UUID id = UUID.randomUUID();
        StaffUserSearchRepository repository = mock(StaffUserSearchRepository.class);
        when(repository.findById(id)).thenReturn(Optional.empty());
        StaffUserQueryService service = new StaffUserQueryService(repository);

        assertThrows(StaffUserNotFoundException.class, () -> service.getStaffUserDetails(id));
    }
}
