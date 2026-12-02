package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editor.villagedraft.api.dto.EligibleRevisorResponse;
import ps.qaryati.api.editor.villagedraft.infrastructure.EligibleRevisorRepository;
import java.util.List;

/** Reads the staff members eligible to receive an editor's submission. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EligibleRevisorQueryService
{
    private final EligibleRevisorRepository repository;

    /** Returns active, unlocked revisors ordered for selection. */
    public List<EligibleRevisorResponse> list()
    {
        return repository.findEligible();
    }
}
