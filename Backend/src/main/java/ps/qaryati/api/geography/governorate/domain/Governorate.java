package ps.qaryati.api.geography.governorate.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ps.qaryati.api.shared.domain.BaseEntity;

import java.util.Locale;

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

    public Governorate(String code, String arabicName, String englishName)
    {
        this.code = normalizeCode(code);
        this.arabicName = requireText(arabicName, "arabicName", 50);
        this.englishName = requireText(englishName, "englishName", 50);
    }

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