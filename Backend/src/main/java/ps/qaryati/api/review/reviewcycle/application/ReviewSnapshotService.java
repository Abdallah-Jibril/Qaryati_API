package ps.qaryati.api.review.reviewcycle.application;

import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.review.reviewcycle.domain.snapshot.SourceSnapshot;

import java.nio.charset.StandardCharsets;

@Service
public class ReviewSnapshotService
{
    private final ObjectMapper objectMapper;
    private final ReviewSnapshotHasher hasher;

    public ReviewSnapshotService(ObjectMapper objectMapper, ReviewSnapshotHasher hasher)
    {
        this.objectMapper = objectMapper;
        this.hasher = hasher;
    }

    /** Small submission-side contract: editorial code can persist these exact JSON values and hash atomically. */
    public ReviewSnapshotBundle prepare(ContentSnapshot content, SourceSnapshot sources)
    {
        return new ReviewSnapshotBundle(write(content), write(sources), hasher.hash(content, sources));
    }

    public VerifiedSnapshot verify(String contentJson, String sourceJson, String storedHash)
    {
        try
        {
            ContentSnapshot content = objectMapper.readValue(contentJson, ContentSnapshot.class);
            SourceSnapshot sources = objectMapper.readValue(sourceJson, SourceSnapshot.class);
            String calculated = hasher.hash(content, sources);
            if (!MessageDigestSupport.constantTimeEquals(calculated, storedHash))
                throw ReviewCycleException.integrityFailure();
            return new VerifiedSnapshot(content, sources);
        }
        catch (ReviewCycleException exception)
        {
            throw exception;
        }
        catch (RuntimeException exception)
        {
            throw ReviewCycleException.integrityFailure();
        }
    }

    private String write(Object value)
    {
        try { return hasher.canonicalJson(objectMapper.valueToTree(value)); }
        catch (IllegalArgumentException exception) { throw ReviewCycleException.integrityFailure(); }
    }

    public record ReviewSnapshotBundle(String contentJson, String sourceJson, String snapshotHash) {}
    public record VerifiedSnapshot(ContentSnapshot content, SourceSnapshot sources) {}

    private static final class MessageDigestSupport
    {
        private static boolean constantTimeEquals(String left, String right)
        {
            if (right == null) return false;
            return java.security.MessageDigest.isEqual(
                    left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
        }
    }
}
