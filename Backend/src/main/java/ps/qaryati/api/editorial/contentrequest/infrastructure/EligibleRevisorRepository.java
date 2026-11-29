package ps.qaryati.api.editorial.contentrequest.infrastructure;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import ps.qaryati.api.editorial.contentrequest.api.dto.EligibleRevisorResponse;
import ps.qaryati.api.security.authentication.domain.StaffUser;
import java.util.List;
import java.util.UUID;

public interface EligibleRevisorRepository extends Repository<StaffUser, UUID>
{
    @Query("""
            select new ps.qaryati.api.editorial.contentrequest.api.dto.EligibleRevisorResponse(u.id, u.fullName)
            from StaffUser u
            where u.role = ps.qaryati.api.security.authentication.domain.StaffRole.REVISOR
              and u.accountStatus = ps.qaryati.api.security.authentication.domain.AccountStatus.ACTIVE
              and u.accountLocked = false
            order by u.fullName, u.id
            """)
    List<EligibleRevisorResponse> findEligible();
}
