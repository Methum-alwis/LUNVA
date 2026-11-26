package com.lunva.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

@Configuration
public class WebMediaConfig implements WebMvcConfigurer {

    /**
     * Resolves the local uploads directory cleanly whether Spring Boot is launched from
     * the repository root or from inside the {@code backend/} module directory.
     */
    public static Path resolveUploadsDir(String... subPaths) {
        Path base = Paths.get("uploads");
        if (!Files.isDirectory(base) && Files.isDirectory(Paths.get("..", "uploads"))) {
            base = Paths.get("..", "uploads");
        }
        Path resolved = base;
        for (String part : subPaths) {
            resolved = resolved.resolve(part);
        }
        return resolved.toAbsolutePath().normalize();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Only expose verified product photography publicly; bank transfer receipts are strictly served via authorized controller
        Path productUploadDir = resolveUploadsDir("products");
        String location = productUploadDir.toUri().toString();
        registry.addResourceHandler("/uploads/products/**")
                .addResourceLocations(location)
                .setCacheControl(CacheControl.maxAge(7, TimeUnit.DAYS).cachePublic());
    }
}
