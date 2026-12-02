package ps.qaryati.api.editor.villagedraft.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editor.villagedraft.infrastructure.DraftLinkAvailabilityRepository;
import java.util.*;
import java.util.stream.Collectors;

/** Read-only business eligibility; URLs belong to the API assembler. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DraftLinkPolicy
{
    private static final String DRAFT = "DRAFT";
    private final DraftLinkAvailabilityRepository repository;

    /**
     * Current owner, version, publication state, and applied changes used to decide which links to expose.
     *
     * @param villageId the village ID
     * @param version the record version used for optimistic concurrency
     * @param published the published supplied to this operation
     * @param appliedChanges the applied changes included in this operation
     * @param deletable the deletable supplied to this operation
     * @param submittable whether the draft has changes with citations and no applied changes
     */
    public record Access(UUID villageId, long version, String status, boolean published, Set<UUID> appliedChanges,
                         boolean deletable, boolean submittable)
    {
        /**
         * Creates an access with its required collaborators or values.
         *
         * @param villageId the village ID
         * @param version the record version used for optimistic concurrency
         * @param published the published supplied to this operation
         * @param appliedChanges the applied changes included in this operation
         * @param deletable the deletable supplied to this operation
         */
        public Access { appliedChanges = Set.copyOf(appliedChanges); }

        /**
         * Checks whether the village is published and the draft matches the returned version.
         *
         * @param village the village ID
         * @param returnedVersion the returned version supplied to this operation
         * @return whether the stated condition holds
         */
        public boolean editable(UUID village, long returnedVersion)
        {
            return (DRAFT.equals(status) || "REJECTED".equals(status))
                    && published && villageId.equals(village) && version == returnedVersion;
        }

        /**
         * Checks whether the draft allows edits and has no applied change blocking an update.
         *
         * @param village the village ID
         * @param returnedVersion the returned version supplied to this operation
         * @return whether the stated condition holds
         */
        public boolean updatable(UUID village, long returnedVersion)
        {
            return editable(village, returnedVersion) && appliedChanges.isEmpty();
        }

        /**
         * Checks whether a delete link is available for the returned version.
         *
         * @param returnedVersion the returned version supplied to this operation
         * @return whether the stated condition holds
         */
        public boolean deletable(long returnedVersion)
        {
            return deletable && version == returnedVersion;
        }

        /**
         * Checks whether the displayed draft can be submitted for review.
         *
         * @param village the village shown in the response
         * @param returnedVersion the draft version shown in the response
         * @return whether the submit link can be displayed
         */
        public boolean submittable(UUID village, long returnedVersion)
        {
            return DRAFT.equals(status) && editable(village, returnedVersion)
                    && submittable && appliedChanges.isEmpty();
        }
    }

    /**
     * Checks a batch of drafts for the owner and reads which navigation actions are currently available.
     *
     * @param owner the editor who owns the request
     * @param requestIds the request IDs included in this operation
     * @return the resulting map
     */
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
                    Objects.requireNonNullElse(root.getRequestStatus(), DRAFT),
                    "PUBLISHED".equals(root.getVillageStatus()), applied,
                    Boolean.TRUE.equals(root.getDeletable()), Boolean.TRUE.equals(root.getSubmittable())));
        });
        return Map.copyOf(result);
    }
}
