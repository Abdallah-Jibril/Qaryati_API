package ps.qaryati.api.editor;

import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import ps.qaryati.api.editor.villagedraft.application.DraftException;

import java.util.UUID;

/** Resolves the authenticated owner for editor draft operations. */
public final class EditorIdentity
{
    /** Prevents instantiation of the identity helper. */
    private EditorIdentity() {}

    /**
     * Resolves the staff ID from a token with the editor role and a valid subject.
     *
     * @param jwt the authenticated staff token
     * @return the editor account ID
     * @throws DraftException if the token does not identify an editor
     */
    public static UUID owner(Jwt jwt)
    {
        if (jwt == null || !"EDITOR".equals(jwt.getClaimAsString("role")))
            throw new DraftException(HttpStatus.FORBIDDEN, "QRY-EDT-FORBIDDEN", "Editor access is required.");
        try
        {
            String subject = jwt.getSubject();
            if (subject == null) throw new IllegalArgumentException("Missing subject.");
            return UUID.fromString(subject);
        }
        catch (IllegalArgumentException _)
        {
            throw new DraftException(HttpStatus.UNAUTHORIZED, "QRY-EDT-INVALID-IDENTITY", "Invalid authenticated identity.");
        }
    }
}
