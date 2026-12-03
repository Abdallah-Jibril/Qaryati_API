package ps.qaryati.api.editorial.dashboard.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editorial.dashboard.infrastructure.EditorDashboardRepository;

import java.util.UUID;

/** Loads dashboard totals for the specified editor. */
@Service
@RequiredArgsConstructor
public class EditorDashboardService
{
    private final EditorDashboardRepository repository;

    /** Reads the editor's counters in a read-only transaction. */
    @Transactional(readOnly = true)
    public EditorDashboardRepository.Counts summary(UUID editorId)
    {
        return repository.counts(editorId);
    }
}
