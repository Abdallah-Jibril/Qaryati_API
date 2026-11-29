package ps.qaryati.api.visitor.geography.governorate.application;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import ps.qaryati.api.visitor.geography.governorate.api.dto.GovernorateSummaryResponse;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;
import ps.qaryati.api.visitor.geography.governorate.infrastructure.GovernorateRepository;
import ps.qaryati.api.visitor.geography.infrastructure.PublicGeographyRevisionRepository;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GovernorateQueryServiceTest
{
    @Mock
    private GovernorateRepository governorateRepository;

    @Mock
    private PublicGeographyRevisionRepository revisions;

    private GovernorateQueryService governorateQueryService;

    @BeforeEach
    void setUp()
    {
        governorateQueryService =
                new GovernorateQueryService(governorateRepository, revisions);
        when(revisions.governoratesRevision()).thenReturn("current governorates revision");
    }

    @Test
    void shouldReturnMappedGovernoratesInRepositoryOrder()
    {
        UUID nablusId = UUID.randomUUID();
        UUID ramallahId = UUID.randomUUID();
        Governorate nablus = governorate(nablusId, "NBS", "نابلس", "Nablus");
        Governorate ramallah = governorate(ramallahId, "RBA", "رام الله والبيرة", "Ramallah and Al-Bireh");

        when(governorateRepository.findAllByOrderByEnglishNameAsc())
                .thenReturn(List.of(nablus, ramallah));

        List<GovernorateSummaryResponse> result =
                governorateQueryService.listGovernorates();

        assertEquals(
                List.of(
                        new GovernorateSummaryResponse(nablusId, "NBS", "نابلس", "Nablus"),
                        new GovernorateSummaryResponse(
                                ramallahId,
                                "RBA",
                                "رام الله والبيرة",
                                "Ramallah and Al-Bireh"
                        )
                ),
                result
        );

        assertSame(result, governorateQueryService.listGovernorates());
        verify(governorateRepository).findAllByOrderByEnglishNameAsc();
    }

    @Test
    void shouldReturnEmptyListWhenNoGovernoratesExist()
    {
        when(governorateRepository.findAllByOrderByEnglishNameAsc())
                .thenReturn(List.of());

        List<GovernorateSummaryResponse> result =
                governorateQueryService.listGovernorates();

        assertEquals(List.of(), result);
        verify(governorateRepository).findAllByOrderByEnglishNameAsc();
    }

    private Governorate governorate(
            UUID id,
            String code,
            String arabicName,
            String englishName
    )
    {
        Governorate governorate =
                new Governorate(code, arabicName, englishName);
        ReflectionTestUtils.setField(governorate, "id", id);
        return governorate;
    }
}
