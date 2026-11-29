package ps.qaryati.api.revisor.reviewrequest.application;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceSnapshot;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;

/** Canonicalizes snapshot JSON and computes its SHA-256 hash. */
@Component
public class ReviewSnapshotHasher
{
    private final ObjectMapper objectMapper;

    /**
     * Creates a review snapshot hasher from the supplied values.
     *
     * @param objectMapper the object mapper used by this component
     */
    public ReviewSnapshotHasher(ObjectMapper objectMapper)
    {
        this.objectMapper = objectMapper;
    }

    /**
     * Checks whether the review snapshot has h.
     *
     * @param content the content supplied to this operation
     * @param sources the sources supplied to this operation
     * @return the hash value
     */
    public String hash(ContentSnapshot content, SourceSnapshot sources)
    {
        ObjectNode envelope = objectMapper.createObjectNode();
        envelope.set("contentSnapshot", objectMapper.valueToTree(content));
        envelope.set("sourceSnapshot", objectMapper.valueToTree(sources));
        byte[] canonical = canonicalJson(envelope).getBytes(StandardCharsets.UTF_8);
        try
        {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonical));
        }
        catch (NoSuchAlgorithmException exception)
        {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    /**
     * Serializes snapshot JSON into the stable form used by its digest.
     *
     * @param value the value to convert or validate
     * @return the canonical JSON value
     */
    public String canonicalJson(JsonNode value)
    {
        try
        {
            return objectMapper.writeValueAsString(canonicalize(value));
        }
        catch (RuntimeException exception)
        {
            throw new IllegalArgumentException("Snapshot cannot be serialized", exception);
        }
    }

    /**
     * Normalizes the order of JSON object keys before hashing.
     *
     * @param value the value to convert or validate
     * @return the resulting JSON node
     */
    private JsonNode canonicalize(JsonNode value)
    {
        if (value.isObject())
        {
            ObjectNode result = objectMapper.createObjectNode();
            value.properties().stream().sorted(Comparator.comparing(java.util.Map.Entry::getKey))
                    .forEach(entry -> result.set(entry.getKey(), canonicalize(entry.getValue())));
            return result;
        }
        if (value.isArray())
        {
            ArrayNode result = objectMapper.createArrayNode();
            value.forEach(item -> result.add(canonicalize(item)));
            return result;
        }
        return value;
    }
}
