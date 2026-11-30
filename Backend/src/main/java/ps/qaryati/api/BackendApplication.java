package ps.qaryati.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

import java.awt.AWTError;
import java.awt.Desktop;
import java.io.IOException;

/** Starts the Spring Boot API and its application components. */
@SpringBootApplication
public class BackendApplication
{
    private static final Logger LOGGER = LoggerFactory.getLogger(BackendApplication.class);

    /**
     * Starts the Spring Boot application with the supplied arguments.
     *
     * @param args the command-line arguments supplied to the application
     */
    public static void main(String[] args)
    {
        boolean developmentLaunch = "file".equals(BackendApplication.class.getResource("BackendApplication.class").getProtocol());
        boolean openBrowser = Boolean.parseBoolean(System.getProperty("qaryati.frontend.open-browser",
                Boolean.toString(developmentLaunch)));
        SpringApplication spring = new SpringApplication(BackendApplication.class);
        spring.setHeadless(!openBrowser);
        ConfigurableApplicationContext application = spring.run(args);
        if (openBrowser && application instanceof ServletWebServerApplicationContext web)
        {
            openWebsite(web);
        }
    }

    /**
     * Opens the local website after Spring has started its servlet server.
     *
     * @param application the ready web application with the assigned server port
     */
    private static void openWebsite(ServletWebServerApplicationContext application)
    {
        var website = UriComponentsBuilder.newInstance().scheme("http").host("localhost")
                .port(application.getWebServer().getPort())
                .path(application.getServletContext().getContextPath()).path("/")
                .build().encode().toUri();
        try
        {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))
            {
                Desktop.getDesktop().browse(website);
                return;
            }
            LOGGER.info("Open the Qaryati website at {}", website);
        }
        catch (IOException | UnsupportedOperationException | SecurityException | AWTError exception)
        {
            LOGGER.warn("Could not open the browser. Open the Qaryati website at {}", website, exception);
        }
    }
}
