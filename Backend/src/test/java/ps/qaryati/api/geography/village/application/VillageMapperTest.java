package ps.qaryati.api.geography.village.application;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.geography.village.domain.Village;

import java.lang.reflect.Constructor;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VillageMapperTest {

    @Test
    void shouldMapVillageToSummaryResponse() throws Exception {

        UUID id = UUID.randomUUID();
        UUID governorateId = UUID.randomUUID();

        Constructor<Village> constructor =
                Village.class.getDeclaredConstructor();

        constructor.setAccessible(true);
        Village village = constructor.newInstance();

        ReflectionTestUtils.setField(village, "id", id);
        ReflectionTestUtils.setField(village, "governorateId", governorateId);
        ReflectionTestUtils.setField(village, "arabicName", "نابلس");
        ReflectionTestUtils.setField(village, "englishName", "Nablus");

        VillageSummaryResponse response =
                VillageMapper.toSummary(village);

        VillageSummaryResponse expected =
                new VillageSummaryResponse(
                        id,
                        "نابلس",
                        "Nablus",
                        governorateId
                );

        assertEquals(expected, response);
    }

    @Test
    void shouldRejectNullVillage() {

        assertThrows(
                NullPointerException.class,
                () -> VillageMapper.toSummary(null)
        );
    }
}