package ps.qaryati.api.visitor.contribution.infrastructure;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.regex.Pattern;

/** Reads bounded Wikidata entity responses and caches validated results by entity and projection. */
@Component
class WikidataClient {
    static final URI WIKIDATA_API = URI.create("https://www.wikidata.org/w/api.php");
    private static final Pattern ENTITY_ID = Pattern.compile("Q[1-9]\\d{0,11}");
    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final long MAX_BYTES = 512L * 1024;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private final ObjectMapper json;
    private final URI endpoint;
    private final Cache<String, JsonNode> entities = Caffeine.newBuilder().maximumSize(128)
            .expireAfterWrite(Duration.ofHours(1)).build();
    private long lastRequest;
    private boolean inFlight;

    /** Uses Wikidata's public HTTPS API for application requests. */
    @Autowired
    WikidataClient(ObjectMapper json) {
        this(json, WIKIDATA_API);
    }

    /** Accepts a test endpoint so HTTP failure cases can be exercised in isolation. */
    WikidataClient(ObjectMapper json, URI endpoint) {
        this.json = json;
        this.endpoint = endpoint;
    }

    /** Loads the requested entity projection from cache or Wikidata. */
    Optional<JsonNode> entity(String id, boolean claims) {
        if (id == null || !ENTITY_ID.matcher(id).matches()) return Optional.empty();
        String key = id + ':' + claims;
        JsonNode cached = entities.getIfPresent(key);
        if (cached != null) return Optional.of(cached);
        return request(id, claims).map(entity -> {
            entities.put(key, entity);
            return entity;
        });
    }

    /** Reserves the lookup slot when no lookup is running and the start interval has elapsed. */
    synchronized boolean startLookup() {
        long now = System.nanoTime();
        if (inFlight || (lastRequest != 0 && now - lastRequest < Duration.ofSeconds(2).toNanos())) return false;
        inFlight = true;
        lastRequest = now;
        return true;
    }

    /** Releases the slot so a later lookup can proceed. */
    synchronized void endLookup() {
        inFlight = false;
    }

    /** Executes the bounded HTTP request and verifies the returned entity identifier. */
    private Optional<JsonNode> request(String id, boolean claims) {
        String fields = claims ? "labels%7Caliases%7Cclaims" : "labels";
        URI uri = URI.create(endpoint + "?action=wbgetentities&format=json&languages=en%7Car&ids=" + id
                + "&props=" + fields);
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(TIMEOUT)
                .header("Accept", "application/json")
                .header("User-Agent", "QaryatiVillageEvidence/1.0 (https://github.com/Abdallah-Jibril/Qaryati_API)")
                .GET().build();
        try {
            var response = http.send(request, info -> HttpResponse.BodySubscribers.limiting(
                    HttpResponse.BodySubscribers.ofByteArray(), MAX_BYTES));
            if (response.statusCode() != 200) return Optional.empty();
            JsonNode entity = json.readTree(response.body()).path("entities").path(id);
            return entity.isObject() && id.equals(entity.path("id").asText()) && !entity.has("missing")
                    ? Optional.of(entity) : Optional.empty();
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (IOException | tools.jackson.core.JacksonException _) {
            return Optional.empty();
        }
    }
}
