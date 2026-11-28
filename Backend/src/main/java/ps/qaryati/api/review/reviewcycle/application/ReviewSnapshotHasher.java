package ps.qaryati.api.review.reviewcycle.application;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import org.springframework.stereotype.Component;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.SourceSnapshot;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;

@Component
public class ReviewSnapshotHasher
{
    private final ObjectMapper objectMapper;

    public ReviewSnapshotHasher(ObjectMapper objectMapper)
    {
        this.objectMapper = objectMapper;
    }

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
