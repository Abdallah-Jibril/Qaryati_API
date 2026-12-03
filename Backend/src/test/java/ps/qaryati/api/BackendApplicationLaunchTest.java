package ps.qaryati.api;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.ResourceLock;
import org.junit.jupiter.api.parallel.Resources;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedConstruction;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.web.server.WebServer;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.mock.web.MockServletContext;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ResourceLock(Resources.SYSTEM_PROPERTIES)
class BackendApplicationLaunchTest
{
    private static final String OPEN_BROWSER = "qaryati.frontend.open-browser";
    private static final String[] ARGS = {"--server.port=8182"};
    private static final URI WEBSITE = URI.create("http://localhost:8182/qaryati/");
    private String previousSetting;

    @BeforeEach
    void rememberSetting()
    {
        previousSetting = System.getProperty(OPEN_BROWSER);
    }

    @AfterEach
    void restoreSetting()
    {
        if (previousSetting == null)
        {
            System.clearProperty(OPEN_BROWSER);
        }
        else
        {
            System.setProperty(OPEN_BROWSER, previousSetting);
        }
    }

    @Test
    void opensTheLocalWebsiteUsingTheStartedServerPort() throws IOException
    {
        System.clearProperty(OPEN_BROWSER);
        try (var spring = springReturning(webApplication()); var systemDesktop = mockStatic(Desktop.class))
        {
            Desktop desktop = mock(Desktop.class);
            systemDesktop.when(Desktop::isDesktopSupported).thenReturn(true);
            systemDesktop.when(Desktop::getDesktop).thenReturn(desktop);
            when(desktop.isSupported(Desktop.Action.BROWSE)).thenReturn(true);

            BackendApplication.main(ARGS);

            verify(spring.constructed().getFirst()).setHeadless(false);
            verify(desktop).browse(WEBSITE);
        }
    }

    @Test
    void canStartHeadlessWithBrowserOpeningDisabled()
    {
        System.setProperty(OPEN_BROWSER, "false");
        try (var spring = springReturning(mock(ServletWebServerApplicationContext.class));
             var systemDesktop = mockStatic(Desktop.class))
        {
            BackendApplication.main(ARGS);

            verify(spring.constructed().getFirst()).setHeadless(true);
            systemDesktop.verifyNoInteractions();
        }
    }

    @Test
    void doesNotOpenABrowserForANonWebContext()
    {
        System.setProperty(OPEN_BROWSER, "true");
        try (var spring = springReturning(mock(ConfigurableApplicationContext.class));
             var systemDesktop = mockStatic(Desktop.class))
        {
            BackendApplication.main(ARGS);

            verify(spring.constructed().getFirst()).run(ARGS);
            systemDesktop.verifyNoInteractions();
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void startsWhenDesktopBrowsingIsUnavailable(boolean desktopSupported)
    {
        System.setProperty(OPEN_BROWSER, "true");
        try (var spring = springReturning(webApplication()); var systemDesktop = mockStatic(Desktop.class))
        {
            Desktop desktop = mock(Desktop.class);
            systemDesktop.when(Desktop::isDesktopSupported).thenReturn(desktopSupported);
            systemDesktop.when(Desktop::getDesktop).thenReturn(desktop);

            assertDoesNotThrow(() -> BackendApplication.main(ARGS));

            verify(spring.constructed().getFirst()).run(ARGS);
            if (desktopSupported)
            {
                verify(desktop).isSupported(Desktop.Action.BROWSE);
            }
            else
            {
                verifyNoInteractions(desktop);
            }
        }
    }

    @Test
    void keepsTheServerAvailableIfTheBrowserFailsToOpen() throws IOException
    {
        System.setProperty(OPEN_BROWSER, "true");
        try (var spring = springReturning(webApplication()); var systemDesktop = mockStatic(Desktop.class))
        {
            Desktop desktop = mock(Desktop.class);
            systemDesktop.when(Desktop::isDesktopSupported).thenReturn(true);
            systemDesktop.when(Desktop::getDesktop).thenReturn(desktop);
            when(desktop.isSupported(Desktop.Action.BROWSE)).thenReturn(true);
            doThrow(new IOException("No browser registered")).when(desktop).browse(WEBSITE);

            assertDoesNotThrow(() -> BackendApplication.main(ARGS));

            verify(spring.constructed().getFirst()).run(ARGS);
            verify(desktop).browse(WEBSITE);
        }
    }

    private static MockedConstruction<SpringApplication> springReturning(ConfigurableApplicationContext application)
    {
        return mockConstruction(SpringApplication.class, (spring, construction) -> when(spring.run(ARGS)).thenReturn(application));
    }

    private static ServletWebServerApplicationContext webApplication()
    {
        WebServer server = mock(WebServer.class);
        when(server.getPort()).thenReturn(8182);
        MockServletContext servletContext = new MockServletContext();
        servletContext.setContextPath("/qaryati");
        var application = mock(ServletWebServerApplicationContext.class);
        when(application.getWebServer()).thenReturn(server);
        when(application.getServletContext()).thenReturn(servletContext);
        return application;
    }
}
