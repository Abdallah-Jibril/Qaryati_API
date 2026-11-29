package ps.qaryati.api;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Starts the Spring Boot API and its application components. */
@SpringBootApplication
public class BackendApplication
{
    /**
     * Starts the Spring Boot application with the supplied arguments.
     *
     * @param args the command-line arguments supplied to the application
     */
    public static void main(String[] args)
    {
        SpringApplication.run(BackendApplication.class, args);
    }
}
