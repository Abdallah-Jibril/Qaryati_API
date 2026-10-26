package ps.qaryati.api.administration.staffuser.application;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSummaryResponse;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StaffUserMapperTest
{
    @Test
    void shouldMapOnlySafeStaffUserFields()
    {
        UUID id = UUID.randomUUID();
        StaffUser staffUser = staffUser(id);

        StaffUserSummaryResponse response = StaffUserMapper.toSummary(staffUser);

        assertEquals(
                new StaffUserSummaryResponse(
                        id,
                        "Ahmad Khalil",
                        StaffRole.EDITOR,
                        AccountStatus.ACTIVE
                ),
                response
        );
    }

    @Test
    void shouldMapPageContentAndMetadata()
    {
        UUID id = UUID.randomUUID();
        var pageable = PageRequest.of(
                1,
                2,
                Sort.by(Sort.Order.asc("fullName"), Sort.Order.asc("id"))
        );
        var page = new PageImpl<>(List.of(staffUser(id)), pageable, 5);

        StaffUserPageResponse response = StaffUserMapper.toPageResponse(page);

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
