package ps.qaryati.api;

import org.junit.jupiter.api.Test;
import org.flywaydb.core.Flyway;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
class BackendApplicationTests extends PostgresIntegrationTest {

    @Autowired
    private Flyway flyway;

    @Test
    void contextLoads() {
        assertEquals(List.of("1", "2", "3", "4", "5"),
                Arrays.stream(flyway.info().applied())
                        .map(migration -> migration.getVersion().toString())
                        .toList());
        assertEquals(0, flyway.info().pending().length);
    }

}
