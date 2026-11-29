package ps.qaryati.api.editorial.dashboard.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editorial.dashboard.infrastructure.EditorDashboardRepository;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EditorDashboardService
{
    private final EditorDashboardRepository repository;

    @Transactional(readOnly = true)
    public EditorDashboardRepository.Counts summary(UUID editorId)
    {
        return repository.counts(editorId);
    }
}
