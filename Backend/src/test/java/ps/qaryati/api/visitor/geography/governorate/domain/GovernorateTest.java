package ps.qaryati.api.visitor.geography.governorate.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class GovernorateTest
{
    @Test
    void shouldNormalizeValidGovernorateValues()
    {
        Governorate governorate = new Governorate(
                " nbs ",
                " نابلس ",
                " Nablus "
        );

        assertAll(
                () -> assertEquals("NBS", governorate.getCode()),
                () -> assertEquals("نابلس", governorate.getArabicName()),
                () -> assertEquals("Nablus", governorate.getEnglishName())
        );
    }

    @Test
    void shouldRejectBlankGovernorateName()
    {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Governorate("NBS", "نابلس", " ")
        );
    }

    @Test
    void shouldRejectInvalidGovernorateCode()
    {
        assertThrows(
                IllegalArgumentException.class,
                () -> new Governorate("N@1", "نابلس", "Nablus")
        );
    }

    @Test
    void shouldRejectGovernorateNameLongerThanFiftyCharacters()
    {
        String longName = "A".repeat(51);

        assertThrows(
                IllegalArgumentException.class,
                () -> new Governorate("NBS", "نابلس", longName)
        );
    }
}
