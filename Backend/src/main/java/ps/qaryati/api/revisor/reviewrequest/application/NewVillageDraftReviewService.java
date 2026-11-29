package ps.qaryati.api.revisor.reviewrequest.application;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import ps.qaryati.api.editor.villagedraft.infrastructure.VillageContentRequestRepository;
import ps.qaryati.api.revisor.reviewrequest.api.RevisorNewVillageDraftController;
import ps.qaryati.api.revisor.reviewrequest.api.dto.NewVillageDraftReviewResponse;
import ps.qaryati.api.shared.web.ApiNavigation;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Loads the current, assigned review of an unpublished new village. */
@Service
@RequiredArgsConstructor
public class NewVillageDraftReviewService
{
    private static final Set<String> REVIEWABLE_VILLAGE_STATUSES = Set.of("DRAFT", "PENDING_REVIEW");

    private final VillageContentRequestRepository requests;
    private final VillageRepository villages;
    private final ReviewCycleQueryService reviews;

    /**
     * Looks up the draft by village ID and reads its verified submission.
     *
     * @param reviewerId the authenticated revisor
     * @param villageId the village selected from the review queue
     * @return the unpublished village, its submitted evidence, and decision links
     */
    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public NewVillageDraftReviewResponse detail(UUID reviewerId, UUID villageId)
    {
        var request = requests.findFirstByVillageIdAndTypeOrderByCreatedAtDescIdDesc(villageId, "NEW_VILLAGE")
                .orElseThrow(ReviewCycleException::newVillageDraftNotFound);
        var review = reviews.detail(reviewerId, request.getId());
        var village = villages.findById(villageId)
                .filter(item -> REVIEWABLE_VILLAGE_STATUSES.contains(item.getStatus()))
                .orElseThrow(ReviewCycleException::inactive);
        var reviewLinks = review.links();
        var links = Map.of("self", ApiNavigation.item(RevisorNewVillageDraftController.class, villageId),
                "review", reviewLinks.get("self"), "queue", reviewLinks.get("queue"),
                "approve", reviewLinks.get("approve"), "reject", reviewLinks.get("reject"));
        return new NewVillageDraftReviewResponse(villageId, village.getArabicName(), village.getEnglishName(),
                village.getStatus(), request.getOriginSuggestionId(), request.getAssignedEditorId(),
                review.requestId(), review.reviewCycleId(), review.requestStatus(), review.submittedAt(),
                review.contentSnapshot(), review.sourceSnapshot().citations(), links);
    }
}
