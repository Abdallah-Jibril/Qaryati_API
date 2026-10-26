package ps.qaryati.api.administration.staffuser.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSearchRequest;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSummaryResponse;
import ps.qaryati.api.administration.staffuser.infrastructure.StaffUserSearchRepository;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class StaffUserQueryServiceTest
{
    @Mock
    private StaffUserSearchRepository staffUserSearchRepository;

    private StaffUserQueryService staffUserQueryService;

    @BeforeEach
    void setUp()
    {
        staffUserQueryService = new StaffUserQueryService(staffUserSearchRepository);
    }

    @Test
    void shouldSearchAndReturnSanitizedPagedStaffUsers()
    {
        UUID id = UUID.randomUUID();
        StaffUser staffUser = staffUser(id);
        StaffUserSearchRequest request = new StaffUserSearchRequest(
                "  ahmad  ",
                StaffRole.EDITOR,
                AccountStatus.ACTIVE,
                1,
                2
        );
        when(staffUserSearchRepository.findAll(
                org.mockito.ArgumentMatchers.<Specification<StaffUser>>any(),
                any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(staffUser),
                org.springframework.data.domain.PageRequest.of(1, 2), 5));

        StaffUserPageResponse response =
                staffUserQueryService.searchStaffUsers(request);

        assertEquals(
                new StaffUserPageResponse(
                        List.of(new StaffUserSummaryResponse(
                                id,
                                "Ahmad Khalil",
                                StaffRole.EDITOR,
                                AccountStatus.ACTIVE
                        )),
                        1,
                        2,
                        5,
                        3
                ),
                response
        );

        ArgumentCaptor<Pageable> pageableCaptor =
                ArgumentCaptor.forClass(Pageable.class);
        verify(staffUserSearchRepository).findAll(
                org.mockito.ArgumentMatchers.<Specification<StaffUser>>any(),
                pageableCaptor.capture()
        );
        Pageable pageable = pageableCaptor.getValue();
        assertEquals(1, pageable.getPageNumber());
        assertEquals(2, pageable.getPageSize());
        assertTrue(pageable.getSort().getOrderFor("fullName").isAscending());
        assertTrue(pageable.getSort().getOrderFor("id").isAscending());
    }

    @Test
    void shouldUseDefaultPaginationAndReturnEmptyPage()
    {
        when(staffUserSearchRepository.findAll(
                org.mockito.ArgumentMatchers.<Specification<StaffUser>>any(),
                argThat((Pageable pageable) -> pageable.getPageNumber() == 0
                        && pageable.getPageSize() == 20)
        )).thenReturn(Page.empty(org.springframework.data.domain.PageRequest.of(0, 20)));

        StaffUserPageResponse response =
                staffUserQueryService.searchStaffUsers(
                        new StaffUserSearchRequest(null, null, null, null, null)
                );

        assertEquals(new StaffUserPageResponse(List.of(), 0, 20, 0, 0), response);
        verify(staffUserSearchRepository).findAll(
                org.mockito.ArgumentMatchers.<Specification<StaffUser>>any(),
                any(Pageable.class)
        );
    }

    private StaffUser staffUser(UUID id)
    {
        StaffUser staffUser = new StaffUser(
                UUID.randomUUID(),
                "Ahmad Khalil",
                "ahmad@example.com",
                "{bcrypt}not-a-real-password-hash",
                StaffRole.EDITOR
        );
        ReflectionTestUtils.setField(staffUser, "id", id);
        return staffUser;
    }
}
