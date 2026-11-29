package ps.qaryati.api.revisor.reviewrequest.application;

import org.junit.jupiter.api.Test;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueItemResponse;
import ps.qaryati.api.revisor.reviewrequest.api.dto.ReviewQueueSort;
import ps.qaryati.api.revisor.reviewrequest.infrastructure.ReviewCycleQueryRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ReviewCycleQueryServiceTest
{
    private final ReviewCycleQueryRepository repository = mock(ReviewCycleQueryRepository.class);
    private final ReviewSnapshotService snapshots = mock(ReviewSnapshotService.class);
    private final ReviewCycleQueryService service = new ReviewCycleQueryService(repository, snapshots);
    private final UUID reviewer = UUID.randomUUID(), request = UUID.randomUUID(), cycle = UUID.randomUUID();

    @Test void returnsPaginationMetadataAndRequestedSort()
    {
        var item = new ReviewQueueItemResponse(request, cycle, 1, UUID.randomUUID(), "ع", "E", "UPDATE_VILLAGE", "T", Instant.now());
        when(repository.findAssignedQueue(reviewer, 1, 2, ReviewQueueSort.OLDEST))
                .thenReturn(new ReviewCycleQueryRepository.QueueResult(List.of(item), 5));
        var result = service.queue(reviewer, 1, 2, ReviewQueueSort.OLDEST);
        assertEquals(3, result.totalPages());
        assertEquals(ReviewQueueSort.OLDEST, result.sort());
        assertEquals(List.of(item), result.content());
    }

    @Test void rejectsAnotherRevisorBeforeReadingSnapshot()
    {
        when(repository.findCurrent(request)).thenReturn(Optional.of(row(UUID.randomUUID(), "PENDING_REVIEW", "IN_REVIEW")));
        var error = assertThrows(ReviewCycleException.class, () -> service.detail(reviewer, request));
        assertEquals("QRY-REV-001", error.getCode());
        verifyNoInteractions(snapshots);
    }

    @Test void distinguishesMissingAndInactiveReviews()
    {
        when(repository.findCurrent(request)).thenReturn(Optional.empty());
        when(repository.requestExists(request)).thenReturn(false, true);
        assertEquals("QRY-REV-002", assertThrows(ReviewCycleException.class,
                () -> service.detail(reviewer, request)).getCode());
        assertEquals("QRY-REV-003", assertThrows(ReviewCycleException.class,
                () -> service.detail(reviewer, request)).getCode());
    }

    @Test void rejectsInactiveRequestOrCycle()
    {
        for (var row : List.of(row(reviewer, "REJECTED", "IN_REVIEW"), row(reviewer, "PENDING_REVIEW", "REJECTED")))
        {
            when(repository.findCurrent(request)).thenReturn(Optional.of(row));
            assertEquals("QRY-REV-003", assertThrows(ReviewCycleException.class,
                    () -> service.detail(reviewer, request)).getCode());
        }
        verifyNoInteractions(snapshots);
    }

    private ReviewCycleQueryRepository.DetailRow row(UUID assigned, String requestStatus, String cycleStatus)
    {
        return new ReviewCycleQueryRepository.DetailRow(request, cycle, assigned, 1, requestStatus, cycleStatus,
                "UPDATE_VILLAGE", "Title", UUID.randomUUID(), "ع", "E", Instant.now(), "{}", "{}", "hash");
    }
}
