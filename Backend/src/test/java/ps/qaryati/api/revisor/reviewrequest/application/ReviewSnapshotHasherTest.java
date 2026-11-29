package ps.qaryati.api.revisor.reviewrequest.application;

import org.junit.jupiter.api.Test;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentChangeSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceCitationSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceSnapshot;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ReviewSnapshotHasherTest
{
    private final JsonMapper json = JsonMapper.builder().build();
    private final ReviewSnapshotHasher hasher = new ReviewSnapshotHasher(json);
    private final UUID first = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private final UUID second = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private ContentChangeSnapshot change(UUID id, String value)
    {
        return new ContentChangeSnapshot(id, "UPDATE", "VILLAGE", first, "title",
                json.readTree("{\"b\":2,\"a\":1}"), json.readTree(value), "reason", "key-" + id);
    }

    private SourceCitationSnapshot citation(UUID id)
    {
        return new SourceCitationSnapshot(id, first, second, "BOOK", "Title", "OFFICIAL",
                "Author", "Publisher", 2020, null, null, "10-12", "section", "note");
    }

    @Test void sourceSnapshotUsesCanonicalCitationLocationFields()
    {
        var serialized = json.valueToTree(SourceSnapshot.versionOne(List.of(citation(first))))
                .get("citations").get(0);
        assertEquals("10-12", serialized.get("pageNumber").asText());
        assertEquals("section", serialized.get("sectionName").asText());
        assertFalse(serialized.has("pageFrom"));
        assertFalse(serialized.has("pageTo"));
        assertFalse(serialized.has("sectionLabel"));
    }

    @Test void semanticOrderingProducesTheSameHash()
    {
        String left = hasher.hash(ContentSnapshot.versionOne(List.of(change(second, "{\"z\":2,\"a\":1}"),
                        change(first, "true"))), SourceSnapshot.versionOne(List.of(citation(second), citation(first))));
        String right = hasher.hash(ContentSnapshot.versionOne(List.of(change(first, "true"),
                        change(second, "{\"a\":1,\"z\":2}"))), SourceSnapshot.versionOne(List.of(citation(first), citation(second))));
        assertEquals(left, right);
    }

    @Test void changedDataChangesHashAndHashIsLowercaseSha256()
    {
        String firstHash = hasher.hash(ContentSnapshot.versionOne(List.of(change(first, "true"))),
                SourceSnapshot.versionOne(List.of()));
        String changedHash = hasher.hash(ContentSnapshot.versionOne(List.of(change(first, "false"))),
                SourceSnapshot.versionOne(List.of()));
        assertNotEquals(firstHash, changedHash);
        assertTrue(firstHash.matches("[0-9a-f]{64}"));
    }

    @Test void snapshotsDefensivelyCopyCollectionsAndJsonValues()
    {
        var mutableNode = json.readTree("{\"value\":1}");
        var change = new ContentChangeSnapshot(first, "UPDATE", "VILLAGE", first, "title",
                null, mutableNode, "reason", "key");
        var list = new ArrayList<ContentChangeSnapshot>();
        list.add(change);
        var snapshot = ContentSnapshot.versionOne(list);
        list.clear();
        ((tools.jackson.databind.node.ObjectNode) mutableNode).put("value", 9);
        assertEquals(1, snapshot.changes().size());
        assertEquals(1, snapshot.changes().getFirst().newValue().get("value").asInt());
        var immutableChanges = snapshot.changes();
        assertThrows(UnsupportedOperationException.class, immutableChanges::clear);
    }
}
