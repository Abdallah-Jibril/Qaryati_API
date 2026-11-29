package ps.qaryati.api.editorial.contentrequest.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.editorial.contentrequest.domain.*;
import ps.qaryati.api.reference.source.domain.Source;
import ps.qaryati.api.reference.source.domain.SourceCitation;
import ps.qaryati.api.reference.source.infrastructure.SourceRepository;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SubmissionCompletenessValidatorTest
{
    private final UUID village = UUID.randomUUID();
    private final UUID sourceId = UUID.randomUUID();
    private final VillageTargetReader targets = mock(VillageTargetReader.class);
    private final SourceRepository sources = mock(SourceRepository.class);
    private final JsonMapper json = JsonMapper.builder().build();
    private final SubmissionCompletenessValidator validator = new SubmissionCompletenessValidator(
            new ContentChangeValidator(), targets, sources, json);

    @BeforeEach void sourceExists()
    {
        Source source = mock(Source.class);
        when(source.getId()).thenReturn(sourceId);
        when(sources.findAllById(any())).thenReturn(List.of(source));
    }

    @Test void rejectsEmptyProposalAndMissingCitationPerChange()
    {
        assertViolation(List.of(), List.of(), "changes");
        var first = change(ChangeOperation.UPDATE, TargetType.VILLAGE, "englishName", "\"Name\"");
        var second = change(ChangeOperation.UPDATE, TargetType.VILLAGE, "historicalOverview", "\"History\"");
        when(targets.read(eq(TargetType.VILLAGE), any(), eq(village))).thenReturn(json.createObjectNode());
        assertViolation(List.of(first, second), List.of(citation(first)), "changes[1].citations");
    }

    @Test void rejectsAppliedUnsupportedAndMalformedStoredChanges()
    {
        var applied = change(ChangeOperation.UPDATE, TargetType.VILLAGE, "englishName", "\"Name\"");
        ReflectionTestUtils.setField(applied, "appliedAt", Instant.now());
        when(targets.read(eq(TargetType.VILLAGE), any(), eq(village))).thenReturn(json.createObjectNode());
        assertViolation(List.of(applied), List.of(citation(applied)), "changes[0]");
        var unsupported = change(null, TargetType.VILLAGE, "englishName", "\"Name\"");
        assertViolation(List.of(unsupported), List.of(citation(unsupported)), "changes[0].operation");
        var malformed = change(ChangeOperation.UPDATE, TargetType.VILLAGE, "englishName", "{broken");
        assertViolation(List.of(malformed), List.of(citation(malformed)), "changes[0].newValue");
    }

    @Test void validatesAddShapeRequiredFieldsAndDuplicateTarget()
    {
        var villageAdd = change(ChangeOperation.ADD, TargetType.VILLAGE, null, "{}");
        assertViolation(List.of(villageAdd), List.of(citation(villageAdd)), "changes[0].newValue");
        var scalar = change(ChangeOperation.ADD, TargetType.LANDMARK, null, "\"invalid\"");
        assertViolation(List.of(scalar), List.of(citation(scalar)), "changes[0].newValue");
        var incomplete = change(ChangeOperation.ADD, TargetType.LANDMARK, null,
                "{\"arabicName\":\"Spring\",\"latitude\":31.5}");
        assertViolation(List.of(incomplete), List.of(citation(incomplete)), "changes[0].newValue.type");
        assertViolation(List.of(incomplete), List.of(citation(incomplete)), "changes[0].newValue.coordinates");
        var complete = change(ChangeOperation.ADD, TargetType.LANDMARK, null,
                "{\"arabicName\":\"Spring\",\"type\":\"SPRING\",\"description\":\"Village spring\"}");
        when(targets.targetExists(eq(TargetType.LANDMARK), any())).thenReturn(true);
        assertViolation(List.of(complete), List.of(citation(complete)), "changes[0].targetId");
        when(targets.targetExists(eq(TargetType.LANDMARK), any())).thenReturn(false);
        assertDoesNotThrow(() -> validator.validate(village, List.of(complete), List.of(citation(complete))));
    }

    @Test void validatesUpdateFieldOwnershipEffectiveValuesAndSources()
    {
        var unknownField = change(ChangeOperation.UPDATE, TargetType.VILLAGE, "unknown", "\"x\"");
        when(targets.read(eq(TargetType.VILLAGE), any(), eq(village))).thenReturn(json.createObjectNode());
        assertViolation(List.of(unknownField), List.of(citation(unknownField)), "changes[0].fieldName");
        var invalidValue = change(ChangeOperation.UPDATE, TargetType.VILLAGE, "englishName", "42");
        assertViolation(List.of(invalidValue), List.of(citation(invalidValue)), "changes[0].newValue");
        var valid = change(ChangeOperation.UPDATE, TargetType.VILLAGE, "englishName", "\"Name\"");
        when(targets.read(eq(TargetType.VILLAGE), any(), eq(village))).thenThrow(DraftException.notFound());
        assertViolation(List.of(valid), List.of(citation(valid)), "changes[0].targetId");
        when(targets.read(eq(TargetType.VILLAGE), any(), eq(village))).thenReturn(json.createObjectNode());
        when(sources.findAllById(any())).thenReturn(List.of());
        assertViolation(List.of(valid), List.of(citation(valid)), "changes[0].citations");
        Source existing = source();
        when(sources.findAllById(any())).thenReturn(List.of(existing));
        assertDoesNotThrow(() -> validator.validate(village, List.of(valid), List.of(citation(valid))));
    }

    private Source source()
    {
        Source source = mock(Source.class);
        when(source.getId()).thenReturn(sourceId);
        return source;
    }

    private ContentChange change(ChangeOperation operation, TargetType type, String field, String value)
    {
        ContentChange change = new ContentChange(UUID.randomUUID(), operation, type, UUID.randomUUID(), field,
                new ContentChange.Values(null, value, null));
        ReflectionTestUtils.setField(change, "id", UUID.randomUUID());
        return change;
    }

    private SourceCitation citation(ContentChange change)
    { return new SourceCitation(change.getId(), sourceId, null, null, null); }

    private void assertViolation(List<ContentChange> changes, List<SourceCitation> citations, String path)
    {
        DraftException error = assertThrows(DraftException.class,
                () -> validator.validate(village, changes, citations));
        assertTrue(error.getViolations().stream().anyMatch(item -> item.field().equals(path)),
                () -> "Expected violation at " + path + " but got " + error.getViolations());
    }
}
