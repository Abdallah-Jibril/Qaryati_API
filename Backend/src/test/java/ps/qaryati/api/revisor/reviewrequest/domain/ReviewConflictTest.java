package ps.qaryati.api.revisor.reviewrequest.domain;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ReviewConflictTest
{
    @Test void evidenceBasedResolutionsBecomeResolved()
    {
        assertResolution(ConflictResolutionType.PREFER_STRONGER_EVIDENCE, ConflictStatus.RESOLVED);
        assertResolution(ConflictResolutionType.KEEP_BOTH_SOURCED_VALUES, ConflictStatus.RESOLVED);
    }

    @Test void notAConflictResolutionUsesItsMatchingFinalStatus()
    {
        assertResolution(ConflictResolutionType.NOT_A_CONFLICT, ConflictStatus.NOT_A_CONFLICT);
    }

    private static void assertResolution(ConflictResolutionType type, ConflictStatus expectedStatus)
    {
        var conflict = new ReviewConflict();
        ReflectionTestUtils.setField(conflict, "status", ConflictStatus.CONFIRMED);
        UUID reviewer = UUID.randomUUID();
        Instant resolvedAt = Instant.parse("2026-11-30T18:30:00Z");

        conflict.resolve(type, "Evidence-backed resolution.", reviewer, resolvedAt);

        assertAll(
                () -> assertEquals(expectedStatus, conflict.getStatus()),
                () -> assertEquals(type, conflict.getResolutionType()),
                () -> assertEquals("Evidence-backed resolution.", conflict.getResolutionReason()),
                () -> assertEquals(reviewer, conflict.getResolvedBy()),
                () -> assertEquals(resolvedAt, conflict.getResolvedAt()));
    }
}
