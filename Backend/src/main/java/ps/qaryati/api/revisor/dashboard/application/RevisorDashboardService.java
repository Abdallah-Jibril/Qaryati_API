package ps.qaryati.api.revisor.dashboard.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.revisor.dashboard.infrastructure.RevisorDashboardRepository;

import java.util.UUID;

/** Provides the current authenticated Revisor's dashboard workload. */
@Service
@RequiredArgsConstructor
public class RevisorDashboardService
{
    private final RevisorDashboardRepository repository;

    /**
     * Reads all current counters in one read-only transaction.
     *
     * @param revisorId authenticated Revisor identifier
     * @return current dashboard counters
     */
    @Transactional(readOnly = true)
    public RevisorDashboardRepository.Counts summary(UUID revisorId)
    {
        return repository.counts(revisorId);
    }
}
