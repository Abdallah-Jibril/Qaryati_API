package ps.qaryati.api.administration.staffuser.application;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.administration.staffuser.api.dto.CreateStaffUserRequest;
import ps.qaryati.api.administration.staffuser.infrastructure.StaffUserSearchRepository;
import ps.qaryati.api.security.authentication.application.PasswordSetupService;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StaffUserCommandServiceTest
{
    @Test
    void createsActiveUserAndSchedulesPasswordSetup()
    {
        StaffUserSearchRepository repository = mock(StaffUserSearchRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        PasswordSetupService setup = mock(PasswordSetupService.class);
        StaffUserCommandService service = new StaffUserCommandService(repository, encoder, setup);
        UUID id = UUID.randomUUID();
        when(encoder.encode(anyString())).thenReturn("temporary-hash");
        when(repository.save(any(StaffUser.class))).thenAnswer(invocation -> {
            StaffUser user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", id);
            assertFalse(user.isPasswordSet());
            return user;
        });
        var response = service.createStaffUser(UUID.randomUUID(),
                new CreateStaffUserRequest("Sara Ahmad", " SARA@example.com ", StaffRole.EDITOR));
        assertEquals(id, response.id());
        assertEquals("sara@example.com", response.email());
        verify(repository).existsByEmail("sara@example.com");
        verify(setup).scheduleInitialPasswordSetup(id);
    }

    @Test
    void rejectsDuplicateEmailWithoutCreatingAccount()
    {
        StaffUserSearchRepository repository = mock(StaffUserSearchRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        PasswordSetupService setup = mock(PasswordSetupService.class);
        StaffUserCommandService service = new StaffUserCommandService(repository, encoder, setup);
        when(repository.existsByEmail("sara@example.com")).thenReturn(true);
        UUID adminId = UUID.randomUUID();
        CreateStaffUserRequest request = new CreateStaffUserRequest("Sara Ahmad", "SARA@example.com", StaffRole.EDITOR);
        assertThrows(StaffEmailAlreadyExistsException.class, () -> service.createStaffUser(adminId, request));
        verify(repository, never()).save(any());
        verifyNoInteractions(encoder, setup);
    }
}
