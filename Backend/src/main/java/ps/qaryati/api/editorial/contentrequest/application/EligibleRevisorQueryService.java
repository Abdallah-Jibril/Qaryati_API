package ps.qaryati.api.editorial.contentrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editorial.contentrequest.api.dto.EligibleRevisorResponse;
import ps.qaryati.api.editorial.contentrequest.infrastructure.EligibleRevisorRepository;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EligibleRevisorQueryService
{
    private final EligibleRevisorRepository repository;

    public List<EligibleRevisorResponse> list()
    {
        return repository.findEligible();
    }
}
