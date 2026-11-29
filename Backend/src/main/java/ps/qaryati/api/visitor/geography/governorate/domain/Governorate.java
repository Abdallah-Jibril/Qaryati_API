package ps.qaryati.api.visitor.geography.governorate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.util.Locale;

/** Administrative district that groups the published villages. */
@Getter
@Entity
@Table(name = "governorates")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Governorate extends BaseEntity
{
    @Column(name = "code", nullable = false, unique = true, length = 10)
    private String code;

    @Column(name = "arabic_name", nullable = false, unique = true, length = 50)
    private String arabicName;

    @Column(name = "english_name", nullable = false, unique = true, length = 50)
    private String englishName;

    /**
     * Creates a governorate with its required collaborators or values.
     *
     * @param code the code that identifies or verifies the record
     * @param arabicName the arabic name supplied to this operation
     * @param englishName the english name supplied to this operation
     */
    public Governorate(String code, String arabicName, String englishName)
    {
        this.code = normalizeCode(code);
        this.arabicName = requireText(arabicName, "arabicName", 50);
        this.englishName = requireText(englishName, "englishName", 50);
    }

    /**
     * Normalizes code for the governorate operation.
     *
     * @param code the code that identifies or verifies the record
     * @return the normalize code value
     */
    private static String normalizeCode(String code)
    {
        String normalizedCode = requireText(code, "code", 10)
                .toUpperCase(Locale.ROOT);

        if (!normalizedCode.matches("[A-Z]{2,10}"))
        {
            throw new IllegalArgumentException(
                    "code must contain between 2 and 10 uppercase English letters"
            );
        }

        return normalizedCode;
    }

    /**
     * Requires text before continuing the governorate operation.
     *
     * @param value the value to convert or validate
     * @param fieldName the field name supplied to this operation
     * @param maximumLength the maximum length supplied to this operation
     * @return the require text value
     */
    private static String requireText(String value, String fieldName, int maximumLength)
    {
        if (value == null || value.isBlank())
        {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maximumLength)
        {
            throw new IllegalArgumentException(
                    fieldName + " must not exceed " + maximumLength + " characters"
            );
        }

        return normalizedValue;
    }
}