package ps.qaryati.api.shared.config;

import java.time.Duration;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Configures browser caching for frontend images with content fingerprints in their filenames. */
@Configuration(proxyBeanMethods = false)
public class FrontendMediaConfiguration implements WebMvcConfigurer
{
    /** Serves versioned images with a long cache lifetime. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry)
    {
        registry.addResourceHandler("/ui/assets/media/**")
                .addResourceLocations("classpath:/static/ui/assets/media/")
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    }
}
