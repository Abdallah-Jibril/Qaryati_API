package ps.qaryati.api.editor.resubmission.api;

import org.junit.jupiter.api.Test;
import ps.qaryati.api.editor.resubmission.api.dto.ResubmissionResponse;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ResubmissionHypermediaAssemblerTest
{
    @Test void preservesResponseAndUsesActualSubmissionId()
    {
        var mapper = JsonMapper.builder().build();
        var assembler = new ResubmissionHypermediaAssembler(mapper);
        for (UUID id : new UUID[] { UUID.randomUUID(), UUID.randomUUID() })
        {
            var response = new ResubmissionResponse(id, "PENDING_REVIEW", 2, 9, Instant.parse("2026-12-01T10:00:00Z"));
            var result = assembler.submitted(response);
            assertEquals(id.toString(), result.get("submissionId").asText());
            assertEquals("PENDING_REVIEW", result.get("status").asText());
            assertEquals(2, result.get("revision").asInt());
            assertEquals(9, result.get("version").asInt());
            assertEquals("/api/v1/editor/submissions/" + id + "/review",
                    result.get("_links").get("review").get("href").asText());
            assertEquals("GET", result.get("_links").get("review").get("method").asText());
            assertEquals("/api/v1/editor/submissions/" + id + "/withdraw",
                    result.get("_links").get("withdraw").get("href").asText());
            assertEquals("POST", result.get("_links").get("withdraw").get("method").asText());
            assertNull(result.get("_links").get("resubmit"));
        }
    }

    @Test void hidesWithdrawalForNonPendingResponse()
    {
        var assembler = new ResubmissionHypermediaAssembler(JsonMapper.builder().build());
        var result = assembler.submitted(new ResubmissionResponse(UUID.randomUUID(), "REJECTED", 2, 9,
                Instant.parse("2026-12-01T10:00:00Z")));
        assertNull(result.get("_links").get("withdraw"));
    }
}
