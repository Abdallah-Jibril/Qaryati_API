package ps.qaryati.api.revisor.dashboard.infrastructure;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RevisorDashboardRepositoryTest
{
    @Mock JdbcTemplate jdbc;

    @Test void returnsAllCountsFromOneScopedAggregateQuery()
    {
        UUID revisorId = UUID.randomUUID();
        var expected = new RevisorDashboardRepository.Counts(3, 7, 2, 5);
        when(jdbc.queryForObject(anyString(), any(RowMapper.class), any(), any(), any())).thenReturn(expected);

        var actual = new RevisorDashboardRepository(jdbc).counts(revisorId);

        assertEquals(expected, actual);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<RowMapper<RevisorDashboardRepository.Counts>> mapper = ArgumentCaptor.forClass(RowMapper.class);
        ArgumentCaptor<String> sql = ArgumentCaptor.forClass(String.class);
        verify(jdbc).queryForObject(sql.capture(), mapper.capture(),
                org.mockito.ArgumentMatchers.eq(revisorId), org.mockito.ArgumentMatchers.eq(revisorId),
                org.mockito.ArgumentMatchers.eq(revisorId));
        assertAll(
                () -> assertEquals(3, count(sql.getValue(), "reviewer_id = ?")),
                () -> assertTrue(sql.getValue().contains("r.status = 'PENDING_REVIEW'")),
                () -> assertTrue(sql.getValue().contains("rc.status = 'IN_REVIEW'")),
                () -> assertTrue(sql.getValue().contains("sc.evidence_status = 'PENDING'")),
                () -> assertTrue(sql.getValue().contains("COUNT(DISTINCT conflicts.id)")),
                () -> assertTrue(sql.getValue().contains("suggestions.type = 'CORRECTION'")),
                () -> assertTrue(sql.getValue().contains("suggestions.status = 'SUBMITTED'")));
    }

    private static int count(String text, String token)
    {
        return (text.length() - text.replace(token, "").length()) / token.length();
    }
}
