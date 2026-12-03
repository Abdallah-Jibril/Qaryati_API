package ps.qaryati.api.visitor.geography;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.context.WebApplicationContext;
import ps.qaryati.api.PostgresIntegrationTest;
import ps.qaryati.api.visitor.geography.governorate.domain.Governorate;
import ps.qaryati.api.visitor.geography.governorate.infrastructure.GovernorateRepository;
import ps.qaryati.api.visitor.geography.village.domain.EconomicActivity;
import ps.qaryati.api.visitor.geography.village.domain.HeritageItem;
import ps.qaryati.api.visitor.geography.village.domain.HistoricalEvent;
import ps.qaryati.api.visitor.geography.village.domain.Landmark;
import ps.qaryati.api.visitor.geography.village.domain.PopulationRecord;
import ps.qaryati.api.visitor.geography.village.domain.PublicFacility;
import ps.qaryati.api.visitor.geography.village.domain.Village;
import ps.qaryati.api.visitor.geography.village.infrastructure.VillageRepository;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.jpa.properties.hibernate.query.immutable_entity_update_query_handling_mode=warning")
class PublicGeographyCachePostgresTest extends PostgresIntegrationTest
{
    private static final String GOVERNORATES = "/api/v1/geography/governorates";
    private static final String VILLAGES = "/api/v1/geography/villages";
    private static final String DETAILS = VILLAGES + "/{id}";
    private static final String TIMELINE = DETAILS + "/timeline";
    private static final String EVENTS = "$.events";
    private static final String EVENT_TITLE = EVENTS + "[0].title";
    private static final String TOTAL_ELEMENTS = "$.totalElements";
    private static final String ENGLISH_NAME = "englishName";
    private static final String STATUS = "status";

    @Autowired private WebApplicationContext context;
    @Autowired private EntityManager entityManager;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private GovernorateRepository governorates;
    @Autowired private VillageRepository villages;
    private MockMvc mvc;
    private TransactionTemplate transactions;

    @BeforeEach
    void setUp()
    {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        transactions = new TransactionTemplate(transactionManager);
    }

    @Test
    void publicCatalogAcceptsAnonymousRequestsAndRejectsAnInvalidBearerToken() throws Exception
    {
        mvc.perform(get(VILLAGES)).andExpect(status().isOk());
        mvc.perform(get(VILLAGES).header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("QRY-AUTH-004"));
    }

    @Test
    void refreshesGovernoratesAfterCommittedInsertsUpdatesAndDeletes() throws Exception
    {
        String originalName = "Test governorate for caching";
        String updatedName = "Updated test governorate for caching";
        Governorate governorate = new Governorate("TGEO", "محافظة اختبار الكاش", originalName);

        mvc.perform(get(GOVERNORATES)).andExpect(status().isOk());
        persist(List.of(governorate));
        String namePath = "$[?(@.id == '%s')].englishName".formatted(governorate.getId());
        try
        {
            mvc.perform(get(GOVERNORATES)).andExpect(jsonPath(namePath).value(contains(originalName)));
            update(governorate, ENGLISH_NAME, updatedName);
            mvc.perform(get(GOVERNORATES)).andExpect(jsonPath(namePath).value(contains(updatedName)));
        }
        finally
        {
            delete(List.of(governorate));
        }
        mvc.perform(get(GOVERNORATES)).andExpect(jsonPath(namePath).isEmpty());
    }

    @Test
    void refreshesPublishedVillageDetailsAndHistoryAfterCommittedChanges() throws Exception
    {
        String overviewPath = "$.historicalOverview";
        String originalOverview = "Village overview";
        String updatedOverview = "Revised village overview";
        String originalTitle = "School opening";
        String updatedTitle = "First school opened";
        UUID suffix = UUID.randomUUID();
        Village village = publishedVillage(governorateId(), "Village " + suffix, "قرية " + suffix);
        ReflectionTestUtils.setField(village, "historicalOverview", originalOverview);
        persist(List.of(village));
        UUID villageId = village.getId();
        try
        {
            mvc.perform(get(DETAILS, villageId)).andExpect(jsonPath(overviewPath).value(originalOverview))
                    .andExpect(jsonPath("$._links.timeline.href").value(VILLAGES + "/" + villageId + "/timeline"));
            update(village, "historicalOverview", updatedOverview);
            mvc.perform(get(DETAILS, villageId)).andExpect(jsonPath(overviewPath).value(updatedOverview));

            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENTS).isEmpty());
            HistoricalEvent event = historicalEvent(villageId, originalTitle);
            persist(List.of(event));
            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENT_TITLE).value(originalTitle));
            update(event, "title", updatedTitle);
            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENT_TITLE).value(updatedTitle));
            delete(List.of(event));
            mvc.perform(get(TIMELINE, villageId)).andExpect(jsonPath(EVENTS).isEmpty());
        }
        finally
        {
            delete(List.of(village));
        }
    }

    @Test
    void refreshesPublishedVillageHighlightsAfterASectionChanges() throws Exception
    {
        String facilities = "$.highlights.publicFacilities";
        String schoolPath = facilities + "[0].englishName";
        Village village = publishedVillage(governorateId(), "Village profile test", "قرية اختبار الملف");
        persist(List.of(village));
        try
        {
            mvc.perform(get(DETAILS, village.getId())).andExpect(status().isOk())
                    .andExpect(jsonPath(facilities).isEmpty());

            Landmark landmark = profileEntry(Landmark.class, village.getId(), "HERITAGE_SITE", "Old stone house");
            HeritageItem heritage = profileEntry(HeritageItem.class, village.getId(), "TRADITIONAL_FOOD", "Village bread");
            EconomicActivity activity = profileEntry(EconomicActivity.class, village.getId(), "AGRICULTURE", "Olive cultivation");
            PublicFacility school = profileEntry(PublicFacility.class, village.getId(), "SCHOOL", "Village school");
            persist(List.of(landmark, heritage, activity, school));
            mvc.perform(get(DETAILS, village.getId())).andExpect(status().isOk())
                    .andExpect(jsonPath("$.highlights.landmarks[0].englishName").value("Old stone house"))
                    .andExpect(jsonPath("$.highlights.heritageItems[0].englishName").value("Village bread"))
                    .andExpect(jsonPath("$.highlights.economicActivities[0].englishName").value("Olive cultivation"))
                    .andExpect(jsonPath(schoolPath).value("Village school"));

            update(school, ENGLISH_NAME, "Primary school");
            mvc.perform(get(DETAILS, village.getId())).andExpect(jsonPath(schoolPath).value("Primary school"));
        }
        finally
        {
            delete(List.of(village));
        }
    }

    @Test
    void refreshesPublishedPopulationFiguresAfterARecordChanges() throws Exception
    {
        String figures = "$.highlights.populationHistory";
        Village village = publishedVillage(governorateId(), "Village population test", "قرية اختبار السكان");
        persist(List.of(village));
        try
        {
            mvc.perform(get(DETAILS, village.getId())).andExpect(status().isOk())
                    .andExpect(jsonPath(figures).isEmpty());

            PopulationRecord figure = BeanUtils.instantiateClass(PopulationRecord.class);
            ReflectionTestUtils.setField(figure, "villageId", village.getId());
            ReflectionTestUtils.setField(figure, "populationValue", 5300L);
            ReflectionTestUtils.setField(figure, "referenceYear", 2026);
            ReflectionTestUtils.setField(figure, "recordType", "OFFICIAL_ESTIMATE");
            ReflectionTestUtils.setField(figure, "notes", "Internal source notes");
            persist(List.of(figure));

            String first = figures + "[0]";
            mvc.perform(get(DETAILS, village.getId()))
                    .andExpect(jsonPath(first + ".population").value(5300))
                    .andExpect(jsonPath(first + ".referenceYear").value(2026))
                    .andExpect(jsonPath(first + ".recordType").value("OFFICIAL_ESTIMATE"))
                    .andExpect(jsonPath(first + ".notes").doesNotExist());

            update(figure, "populationValue", 5400L);
            mvc.perform(get(DETAILS, village.getId()))
                    .andExpect(jsonPath(first + ".population").value(5400));
        }
        finally
        {
            delete(List.of(village));
        }
    }

    @Test
    void refreshesTheFirstVillagePageAfterNamesAndPublicationChange() throws Exception
    {
        String namePrefix = "0 Cache village " + UUID.randomUUID().toString().substring(0, 8) + " ";
        UUID governorateId = governorateId();
        List<Village> pageVillages = IntStream.rangeClosed(10, 20)
                .mapToObj(index -> publishedVillage(governorateId, namePrefix + index, "قرية " + namePrefix + index))
                .toList();
        persist(pageVillages);
        Village firstVillage = pageVillages.getFirst();
        Village laterVillage = pageVillages.getLast();
        String namePath = "$.content[?(@.id == '%s')].englishName".formatted(firstVillage.getId());
        String updatedName = namePrefix + "10 renamed";
        String archived = Village.AdministrativeStatus.ARCHIVED.name();
        String published = Village.AdministrativeStatus.PUBLISHED.name();

        try
        {
            long total = villages.countByStatus(published);
            mvc.perform(get(VILLAGES)).andExpect(status().isOk())
                    .andExpect(jsonPath(namePath).value(contains(namePrefix + "10")))
                    .andExpect(jsonPath("$.content[0]._links.self.href").value(VILLAGES + "/" + firstVillage.getId()))
                    .andExpect(jsonPath("$._links.next.href").value(VILLAGES + "?page=1&size=10"))
                    .andExpect(jsonPath(TOTAL_ELEMENTS).value(total));

            update(firstVillage, ENGLISH_NAME, updatedName);
            mvc.perform(get(VILLAGES)).andExpect(jsonPath(namePath).value(contains(updatedName)));

            update(laterVillage, STATUS, archived);
            mvc.perform(get(VILLAGES)).andExpect(jsonPath(namePath).value(contains(updatedName)))
                    .andExpect(jsonPath(TOTAL_ELEMENTS).value(total - 1));

            update(firstVillage, STATUS, archived);
            mvc.perform(get(VILLAGES)).andExpect(jsonPath(namePath).isEmpty());
            update(firstVillage, STATUS, published);
            mvc.perform(get(VILLAGES)).andExpect(jsonPath(namePath).value(contains(updatedName)));
        }
        finally
        {
            delete(pageVillages);
        }
    }

    private UUID governorateId()
    {
        return governorates.findAllByOrderByEnglishNameAsc().getFirst().getId();
    }

    private static Village publishedVillage(UUID governorateId, String name, String arabicName)
    {
        Village village = Village.draft(governorateId, arabicName, name, null, null, null);
        village.updateAdministrativeStatus(Village.AdministrativeStatus.PUBLISHED);
        return village;
    }

    private static HistoricalEvent historicalEvent(UUID villageId, String title)
    {
        HistoricalEvent event = BeanUtils.instantiateClass(HistoricalEvent.class);
        ReflectionTestUtils.setField(event, "villageId", villageId);
        ReflectionTestUtils.setField(event, "title", title);
        ReflectionTestUtils.setField(event, "description", "The first school opened in the village");
        ReflectionTestUtils.setField(event, "startYear", 1930);
        ReflectionTestUtils.setField(event, "datePrecision", "EXACT_YEAR");
        return event;
    }

    private static <T extends BaseEntity> T profileEntry(Class<T> type, UUID villageId, String category, String name)
    {
        T entry = BeanUtils.instantiateClass(type);
        ReflectionTestUtils.setField(entry, "villageId", villageId);
        ReflectionTestUtils.setField(entry, "type", category);
        ReflectionTestUtils.setField(entry, "arabicName", "سجل القرية");
        ReflectionTestUtils.setField(entry, ENGLISH_NAME, name);
        ReflectionTestUtils.setField(entry, "description", "A published village profile entry");
        return entry;
    }

    private void persist(List<? extends BaseEntity> rows)
    {
        transactions.executeWithoutResult(status -> rows.forEach(entityManager::persist));
    }

    private void update(BaseEntity row, String field, Object value)
    {
        transactions.executeWithoutResult(status -> updateField(row.getClass(), row.getId(), field, value));
    }

    private <T extends BaseEntity> void updateField(Class<T> entity, UUID id, String field, Object value)
    {
        var criteria = entityManager.getCriteriaBuilder();
        var update = criteria.createCriteriaUpdate(entity);
        var target = update.from(entity);
        update.set(target.get(field), value).where(criteria.equal(target.get("id"), id));
        entityManager.createQuery(update).executeUpdate();
    }

    private void delete(List<? extends BaseEntity> rows)
    {
        transactions.executeWithoutResult(status -> rows.forEach(row ->
                entityManager.remove(entityManager.getReference(row.getClass(), row.getId()))));
    }
}
