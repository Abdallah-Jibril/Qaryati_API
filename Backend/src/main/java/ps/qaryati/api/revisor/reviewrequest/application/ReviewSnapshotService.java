package ps.qaryati.api.revisor.reviewrequest.application;

import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.ContentSnapshot;
import ps.qaryati.api.revisor.reviewrequest.domain.snapshot.SourceSnapshot;

import java.nio.charset.StandardCharsets;

/** Creates review snapshots and verifies persisted snapshots before serving them. */
@Service
public class ReviewSnapshotService
{
    private final ObjectMapper objectMapper;
    private final ReviewSnapshotHasher hasher;

    /**
     * Creates a review snapshot service from the supplied values.
     *
     * @param objectMapper the object mapper used by this component
     * @param hasher the hasher supplied to this operation
     */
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

    /**
     * Checks the stored snapshot hash before deserializing verified content and sources.
     *
     * @param contentJson the content JSON supplied to this operation
     * @param sourceJson the source JSON supplied to this operation
     * @param storedHash the stored hash supplied to this operation
     * @return the resulting verified snapshot
     */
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
        catch (RuntimeException _)
        {
            throw ReviewCycleException.integrityFailure();
        }
    }

    /**
     * Writes the supplied data for the review snapshot.
     *
     * @param value the value to convert or validate
     * @return the write value
     */
    private String write(Object value)
    {
        try { return hasher.canonicalJson(objectMapper.valueToTree(value)); }
        catch (IllegalArgumentException _) { throw ReviewCycleException.integrityFailure(); }
    }

    /**
     * Canonical content and source snapshots with the hash stored for verification.
     *
     * @param contentJson the content JSON supplied to this operation
     * @param sourceJson the source JSON supplied to this operation
     * @param snapshotHash the snapshot hash supplied to this operation
     */
    public record ReviewSnapshotBundle(String contentJson, String sourceJson, String snapshotHash) {}
    /**
     * Content and source snapshots returned after a successful integrity check.
     *
     * @param content the content supplied to this operation
     * @param sources the sources supplied to this operation
     */
    public record VerifiedSnapshot(ContentSnapshot content, SourceSnapshot sources) {}

    /** Compares snapshot digests in constant time. */
    private static final class MessageDigestSupport
    {
        /**
         * Compares two snapshot hashes without an early exit on differing bytes.
         *
         * @param left the left supplied to this operation
         * @param right the right supplied to this operation
         * @return whether the stated condition holds
         */
        private static boolean constantTimeEquals(String left, String right)
        {
            if (right == null) return false;
            return java.security.MessageDigest.isEqual(
                    left.getBytes(StandardCharsets.UTF_8), right.getBytes(StandardCharsets.UTF_8));
        }
    }
}
