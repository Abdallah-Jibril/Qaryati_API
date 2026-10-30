package ps.qaryati.api.administration.staffuser.application;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserDetailsResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserPageResponse;
import ps.qaryati.api.administration.staffuser.api.dto.StaffUserSearchRequest;
import ps.qaryati.api.administration.staffuser.infrastructure.StaffUserSearchRepository;
import ps.qaryati.api.administration.staffuser.infrastructure.StaffUserSpecifications;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class StaffUserQueryService
{
    private final StaffUserSearchRepository staffUserSearchRepository;

    public StaffUserQueryService(
            StaffUserSearchRepository staffUserSearchRepository
    )
    {
        this.staffUserSearchRepository = staffUserSearchRepository;
    }

    public StaffUserPageResponse searchStaffUsers(
            StaffUserSearchRequest request
    )
    {
        Objects.requireNonNull(request, "request must not be null");

        Specification<StaffUser> specification =
                StaffUserSpecifications.matching(
                        request.search(),
                        request.role(),
                        request.status()
                );

        Pageable pageable = PageRequest.of(
                request.page(),
                request.size(),
                Sort.by(
                        Sort.Order.asc("fullName"),
                        Sort.Order.asc("id")
                )
        );

        Page<StaffUser> staffUsers =
                staffUserSearchRepository.findAll(specification, pageable);

        return StaffUserMapper.toPageResponse(staffUsers);
    }

    public StaffUserDetailsResponse getStaffUserDetails(UUID userId)
    {
        Objects.requireNonNull(userId, "userId must not be null");

        StaffUser staffUser = staffUserSearchRepository.findById(userId)
                .orElseThrow(StaffUserNotFoundException::new);

        return StaffUserMapper.toDetails(staffUser);
    }
}