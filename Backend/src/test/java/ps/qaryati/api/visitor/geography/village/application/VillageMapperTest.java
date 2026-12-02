package ps.qaryati.api.visitor.geography.village.application;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import ps.qaryati.api.visitor.geography.village.api.dto.VillageDetailsResponse;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageHighlights;
import ps.qaryati.api.visitor.geography.village.api.dto.VillageSummaryResponse;
import ps.qaryati.api.visitor.geography.village.domain.Village;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VillageMapperTest {

    // =====================================================
    // EXISTING TEST 1: Map village to summary
    // =====================================================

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
                        governorateId,
                        null,
                        null
                );

        assertEquals(expected, response);
    }

    // =====================================================
    // EXISTING TEST 2: Reject null village for summary
    // =====================================================

    @Test
    void shouldRejectNullVillage() {

        assertThrows(
                NullPointerException.class,
                () -> VillageMapper.toSummary(null)
        );
    }

    // =====================================================
    // NEW TEST 3: Map village to details
    // =====================================================

    @Test
    void shouldMapVillageToDetailsResponse() throws Exception {

        UUID id = UUID.randomUUID();
        UUID governorateId = UUID.randomUUID();

        Constructor<Village> constructor =
                Village.class.getDeclaredConstructor();

        constructor.setAccessible(true);
        Village village = constructor.newInstance();

        ReflectionTestUtils.setField(village, "id", id);
        ReflectionTestUtils.setField(village, "governorateId", governorateId);
        ReflectionTestUtils.setField(village, "arabicName", "بيتا");
        ReflectionTestUtils.setField(village, "englishName", "Beita");

        ReflectionTestUtils.setField(
                village, "latitude", new BigDecimal("32.000000")
        );

        ReflectionTestUtils.setField(
                village, "longitude", new BigDecimal("35.000000")
        );

        ReflectionTestUtils.setField(
                village, "nameOrigin", "Village name origin"
        );

        ReflectionTestUtils.setField(
                village, "locationDescription", "Near Nablus"
        );

        ReflectionTestUtils.setField(
                village, "elevationMeters", new BigDecimal("500.00")
        );

        ReflectionTestUtils.setField(
                village, "landAreaDunams", new BigDecimal("10000.00")
        );

        ReflectionTestUtils.setField(
                village, "historicalOverview", "Historical information"
        );

        ReflectionTestUtils.setField(
                village, "localAuthorityName", "Beita Municipality"
        );

        ReflectionTestUtils.setField(
                village, "localAuthorityType", "MUNICIPALITY"
        );

        var highlights = new VillageHighlights(List.of(), List.of(), List.of(), List.of(), List.of());
        VillageDetailsResponse response =
                VillageMapper.toDetails(village, highlights);

        VillageDetailsResponse expected =
                new VillageDetailsResponse(
                        id,
                        governorateId,
                        "بيتا",
                        "Beita",
                        new BigDecimal("32.000000"),
                        new BigDecimal("35.000000"),
                        "Village name origin",
                        "Near Nablus",
                        new BigDecimal("500.00"),
                        new BigDecimal("10000.00"),
                        "Historical information",
                        "Beita Municipality",
                        "MUNICIPALITY",
                        highlights
                );

        assertEquals(expected, response);
    }

    // =====================================================
    // NEW TEST 4: Reject null village for details
    // =====================================================

    @Test
    void shouldRejectNullVillageForDetails() {

        assertThrows(
                NullPointerException.class,
                () -> VillageMapper.toDetails(null, null)
        );
    }
}
