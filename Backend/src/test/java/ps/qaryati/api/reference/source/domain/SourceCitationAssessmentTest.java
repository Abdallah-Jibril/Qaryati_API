package ps.qaryati.api.reference.source.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class SourceCitationAssessmentTest
{
    private final UUID revisor = UUID.randomUUID();
    private final Instant now = Instant.parse("2026-11-07T10:00:00Z");

    @Test void pendingCitationCanBeAccepted()
    {
        SourceCitation citation = citation();
        citation.assess(EvidenceStatus.ACCEPTED, revisor, "  Direct support.  ", now);
        assertAll(() -> assertEquals(EvidenceStatus.ACCEPTED, citation.getEvidenceStatus()),
                () -> assertEquals(revisor, citation.getAssessedBy()),
                () -> assertEquals("Direct support.", citation.getAssessmentNote()),
                () -> assertEquals(now, citation.getAssessedAt()));
    }

    @Test void pendingCitationCanBeRejectedWithReason()
    {
        SourceCitation citation = citation();
        citation.assess(EvidenceStatus.REJECTED, revisor, "Does not support the claim.", now);
        assertEquals(EvidenceStatus.REJECTED, citation.getEvidenceStatus());
    }

    @Test void rejectionWithoutMeaningfulReasonFails()
    {
        SourceCitation citation = citation();
        assertThrows(IllegalArgumentException.class,
                () -> citation.assess(EvidenceStatus.REJECTED, revisor, "  ", now));
    }

    @Test void reassessmentFails()
    {
        SourceCitation citation = citation();
        citation.assess(EvidenceStatus.ACCEPTED, revisor, null, now);
        assertThrows(IllegalStateException.class,
                () -> citation.assess(EvidenceStatus.REJECTED, revisor, "Changed mind.", now));
    }

    @Test void revisingAnAssessedCitationResetsAssessment()
    {
        SourceCitation citation = citation();
        citation.assess(EvidenceStatus.ACCEPTED, revisor, "Supported.", now);
        citation.reviseNote("Revised reference");
        assertAll(() -> assertEquals(EvidenceStatus.PENDING, citation.getEvidenceStatus()),
                () -> assertNull(citation.getAssessedBy()), () -> assertNull(citation.getAssessmentNote()),
                () -> assertNull(citation.getAssessedAt()));
    }

    @ParameterizedTest
    @NullSource
    @EnumSource(value = EvidenceStatus.class, names = "PENDING")
    void incompleteDecisionLeavesCitationPending(EvidenceStatus decision)
    {
        SourceCitation citation = citation();

        assertThrows(IllegalArgumentException.class, () -> citation.assess(decision, revisor, null, now));
        assertEquals(EvidenceStatus.PENDING, citation.getEvidenceStatus());
    }

    @Test void assessmentRequiresBothReviewerAndTime()
    {
        SourceCitation citation = citation();

        assertThrows(IllegalArgumentException.class, () -> citation.assess(EvidenceStatus.ACCEPTED, null, null, now));
        assertThrows(IllegalArgumentException.class, () -> citation.assess(EvidenceStatus.ACCEPTED, revisor, null, null));
        assertEquals(EvidenceStatus.PENDING, citation.getEvidenceStatus());
    }

    private static SourceCitation citation()
    {
        return new SourceCitation(UUID.randomUUID(), UUID.randomUUID(), "12", "History", "Reference");
    }
}
