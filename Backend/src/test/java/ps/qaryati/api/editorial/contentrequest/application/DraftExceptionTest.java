package ps.qaryati.api.editorial.contentrequest.application;

import org.junit.jupiter.api.Test;
import ps.qaryati.api.shared.error.FieldViolation;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class DraftExceptionTest
{
    @Test void preservesValidationResponseAfterSerialization() throws Exception
    {
        var errors = new ArrayList<>(List.of(new FieldViolation("changes[0].newValue", "Invalid", "INVALID_VALUE")));
        DraftException original = DraftException.invalid(errors);
        errors.clear();
        byte[] serialized;
        try (var bytes = new ByteArrayOutputStream(); var output = new ObjectOutputStream(bytes))
        {
            output.writeObject(original);
            output.flush();
            serialized = bytes.toByteArray();
        }
        try (var input = new ObjectInputStream(new ByteArrayInputStream(serialized)))
        {
            DraftException restored = (DraftException) input.readObject();
            assertEquals(original.getMessage(), restored.getMessage());
            assertEquals(original.getCode(), restored.getCode());
            assertEquals(original.getStatus(), restored.getStatus());
            assertEquals(original.getViolations(), restored.getViolations());
            assertEquals(1, restored.getViolations().size());
            var violations = restored.getViolations();
            assertThrows(UnsupportedOperationException.class, violations::clear);
        }
    }
}
