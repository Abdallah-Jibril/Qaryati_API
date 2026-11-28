package ps.qaryati.api.editorial.contentrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editorial.contentrequest.infrastructure.DraftLinkAvailabilityRepository;
import java.util.*;
import java.util.stream.Collectors;

/** Read-only business eligibility; URLs belong to the API assembler. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DraftLinkPolicy
{
    private final DraftLinkAvailabilityRepository repository;

    public record Access(UUID villageId, long version, boolean published, Set<UUID> appliedChanges,
                         boolean deletable)
    {
        public Access { appliedChanges = Set.copyOf(appliedChanges); }

        public boolean editable(UUID village, long returnedVersion)
        {
            return published && villageId.equals(village) && version == returnedVersion;
        }

        public boolean updatable(UUID village, long returnedVersion)
        {
            return editable(village, returnedVersion) && appliedChanges.isEmpty();
        }

        public boolean deletable(long returnedVersion)
        {
            return deletable && version == returnedVersion;
        }
    }

    public Map<UUID, Access> load(UUID owner, Collection<UUID> requestIds)
    {
        if (requestIds.isEmpty()) return Map.of();
        var grouped = repository.findAvailable(owner, requestIds).stream()
                .collect(Collectors.groupingBy(DraftLinkAvailabilityRepository.Availability::getRequestId));
        Map<UUID, Access> result = new HashMap<>();
        grouped.forEach((id, rows) -> {
            var root = rows.getFirst();
            var applied = rows.stream().map(DraftLinkAvailabilityRepository.Availability::getAppliedChangeId)
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            result.put(id, new Access(root.getVillageId(), root.getVersion(),
                    "PUBLISHED".equals(root.getVillageStatus()), applied,
                    Boolean.TRUE.equals(root.getDeletable())));
        });
        return Map.copyOf(result);
    }
}
