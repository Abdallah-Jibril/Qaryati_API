package ps.qaryati.api.visitor.geography.governorate.application;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.visitor.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GovernorateMapperTest
{
    @Test
    void shouldMapGovernorateToSummaryResponse()
    {
        UUID id = UUID.randomUUID();
        Governorate governorate = new Governorate("NBS", "نابلس", "Nablus");
        ReflectionTestUtils.setField(governorate, "id", id);

        GovernorateSummaryResponse response =
                GovernorateMapper.toSummary(governorate);

        GovernorateSummaryResponse expected =
                new GovernorateSummaryResponse(id, "NBS", "نابلس", "Nablus");

        assertEquals(expected, response);
    }

    @Test
    void shouldRejectNullGovernorate()
    {
        assertThrows(
                NullPointerException.class,
                () -> GovernorateMapper.toSummary(null)
        );
    }
}
