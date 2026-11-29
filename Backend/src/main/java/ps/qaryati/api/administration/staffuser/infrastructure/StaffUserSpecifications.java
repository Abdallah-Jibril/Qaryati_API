package ps.qaryati.api.administration.staffuser.infrastructure;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Composes database predicates for an administrator’s staff search filters. */
public final class StaffUserSpecifications
{
    /** Initializes a staff user specifications. */
    private StaffUserSpecifications()
    {
    }

    /**
     * Builds a database predicate for the staff search criteria.
     *
     * @param search the filters and pagination selected by the caller
     * @param role the role supplied to this operation
     * @param status the status used for validation or filtering
     * @return the resulting specification
     */
    public static Specification<StaffUser> matching(
            String search,
            StaffRole role,
            AccountStatus status
    )
    {
        return (root, query, criteriaBuilder) ->
        {
            List<Predicate> predicates = new ArrayList<>();

            if (search != null && !search.isBlank())
            {
                String normalizedSearch = "%"
                        + escapeLike(search.trim().toLowerCase(Locale.ROOT))
                        + "%";

                Predicate fullNameMatches = criteriaBuilder.like(
                        criteriaBuilder.lower(root.<String>get("fullName")),
                        normalizedSearch,
                        '\\'
                );

                Predicate emailMatches = criteriaBuilder.like(
                        criteriaBuilder.lower(root.<String>get("email")),
                        normalizedSearch,
                        '\\'
                );

                predicates.add(
                        criteriaBuilder.or(fullNameMatches, emailMatches)
                );
            }

            if (role != null)
            {
                predicates.add(
                        criteriaBuilder.equal(root.get("role"), role)
                );
            }

            if (status != null)
            {
                predicates.add(
                        criteriaBuilder.equal(
                                root.get("accountStatus"),
                                status
                        )
                );
            }

            return criteriaBuilder.and(
                    predicates.toArray(Predicate[]::new)
            );
        };
    }

    /**
     * Escapes SQL LIKE wildcard characters so they are searched as text.
     *
     * @param value the value to convert or validate
     * @return the escape like value
     */
    private static String escapeLike(String value)
    {
        return value
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}