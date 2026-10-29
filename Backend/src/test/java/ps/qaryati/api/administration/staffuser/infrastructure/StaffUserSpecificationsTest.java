package ps.qaryati.api.administration.staffuser.infrastructure;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import ps.qaryati.api.security.authentication.domain.AccountStatus;
import ps.qaryati.api.security.authentication.domain.StaffRole;
import ps.qaryati.api.security.authentication.domain.StaffUser;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StaffUserSpecificationsTest
{
    @Test
    void shouldMatchEscapedSearchRoleAndStatus()
    {
        Root<StaffUser> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class);

        Path<String> fullName = mock(Path.class);
        Path<String> email = mock(Path.class);
        Path<StaffRole> role = mock(Path.class);
        Path<AccountStatus> status = mock(Path.class);
        Expression<String> loweredFullName = mock(Expression.class);
        Expression<String> loweredEmail = mock(Expression.class);

        Predicate fullNamePredicate = mock(Predicate.class);
        Predicate emailPredicate = mock(Predicate.class);
        Predicate searchPredicate = mock(Predicate.class);
        Predicate rolePredicate = mock(Predicate.class);
        Predicate statusPredicate = mock(Predicate.class);
        Predicate expectedPredicate = mock(Predicate.class);

        when(root.<String>get("fullName")).thenReturn(fullName);
        when(root.<String>get("email")).thenReturn(email);
        when(root.<StaffRole>get("role")).thenReturn(role);
        when(root.<AccountStatus>get("accountStatus")).thenReturn(status);
        when(criteriaBuilder.lower(fullName)).thenReturn(loweredFullName);
        when(criteriaBuilder.lower(email)).thenReturn(loweredEmail);
        when(criteriaBuilder.like(loweredFullName, "%ah\\%\\_\\\\mad%", '\\'))
                .thenReturn(fullNamePredicate);
        when(criteriaBuilder.like(loweredEmail, "%ah\\%\\_\\\\mad%", '\\'))
                .thenReturn(emailPredicate);
        when(criteriaBuilder.or(fullNamePredicate, emailPredicate))
                .thenReturn(searchPredicate);
        when(criteriaBuilder.equal(role, StaffRole.EDITOR))
                .thenReturn(rolePredicate);
        when(criteriaBuilder.equal(status, AccountStatus.ACTIVE))
                .thenReturn(statusPredicate);
        when(criteriaBuilder.and(searchPredicate, rolePredicate, statusPredicate))
                .thenReturn(expectedPredicate);

        Specification<StaffUser> specification = StaffUserSpecifications.matching(
                "  Ah%_\\Mad  ",
                StaffRole.EDITOR,
                AccountStatus.ACTIVE
        );

        Predicate actualPredicate = specification.toPredicate(
                root,
                query,
                criteriaBuilder
        );

        assertSame(expectedPredicate, actualPredicate);
        verify(criteriaBuilder).like(loweredFullName, "%ah\\%\\_\\\\mad%", '\\');
        verify(criteriaBuilder).like(loweredEmail, "%ah\\%\\_\\\\mad%", '\\');
        verify(criteriaBuilder).equal(role, StaffRole.EDITOR);
        verify(criteriaBuilder).equal(status, AccountStatus.ACTIVE);
    }

    @Test
    void shouldCreateMatchAllPredicateWhenFiltersAreBlank()
    {
        Root<StaffUser> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class);
        Predicate expectedPredicate = mock(Predicate.class);

        when(criteriaBuilder.and(any(Predicate[].class)))
                .thenReturn(expectedPredicate);

        Predicate actualPredicate = StaffUserSpecifications.matching(
                "  ",
                null,
                null
        ).toPredicate(root, query, criteriaBuilder);

        assertSame(expectedPredicate, actualPredicate);
        verify(criteriaBuilder).and(any(Predicate[].class));
        verify(criteriaBuilder, never()).like(
                any(Expression.class),
                any(String.class),
                any(Character.class)
        );
        verify(criteriaBuilder, never()).equal(any(Expression.class), any());
    }
}
