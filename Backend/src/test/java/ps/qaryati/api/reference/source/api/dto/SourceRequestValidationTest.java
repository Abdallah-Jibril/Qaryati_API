package ps.qaryati.api.reference.source.api.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ps.qaryati.api.reference.source.domain.AuthorityType;
import ps.qaryati.api.reference.source.domain.SourceType;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SourceRequestValidationTest
{
    private static jakarta.validation.ValidatorFactory validatorFactory;
    private static Validator validator;

    @BeforeAll
    static void setUpValidator()
    {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void closeValidatorFactory()
    {
        validatorFactory.close();
    }

    @Test
    void shouldAcceptValidCreateAndUpdateRequests()
    {
        CreateSourceRequest createRequest = new CreateSourceRequest(
                SourceType.BOOK,
                "Village history",
                AuthorityType.COMMUNITY,
                null,
                null,
                2020,
                "https://example.com/source",
                null
        );
        UpdateSourceRequest updateRequest = new UpdateSourceRequest(
                SourceType.BOOK,
                "Village history",
                AuthorityType.COMMUNITY,
                null,
                null,
                1000,
                null,
                null
        );

        assertTrue(validator.validate(createRequest).isEmpty());
        assertTrue(validator.validate(updateRequest).isEmpty());
    }

    @Test
    void shouldRejectInvalidConfirmedFields()
    {
        CreateSourceRequest request = new CreateSourceRequest(
                null,
                " ",
                null,
                "A".repeat(101),
                "P".repeat(101),
                999,
                "not a url",
                null
        );

        assertEquals(7, validator.validate(request).size());
    }

    @Test
    void shouldAcceptPublicationYearUpperBoundary()
    {
        UpdateSourceRequest request = new UpdateSourceRequest(
                SourceType.ARCHIVE,
                "Archive record",
                AuthorityType.LOCAL_INSTITUTION,
                null,
                null,
                2200,
                null,
                null
        );

        assertTrue(validator.validate(request).isEmpty());
    }
}
