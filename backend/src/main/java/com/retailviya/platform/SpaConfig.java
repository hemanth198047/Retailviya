package com.retailviya.platform;

import java.io.IOException;
import java.nio.file.Path;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

/** Serves the built web app, falling back to index.html for client-side routes. */
@Configuration
class SpaConfig implements WebMvcConfigurer {
    private final AppProperties props;

    SpaConfig(AppProperties props) {
        this.props = props;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (props.staticDir() == null || props.staticDir().isBlank()) {
            return;
        }
        String root = Path.of(props.staticDir()).toAbsolutePath().toUri().toString();
        registry.addResourceHandler("/**").addResourceLocations(root.endsWith("/") ? root : root + "/")
                .resourceChain(false)
                .addResolver(new PathResourceResolver() {
                    @Override
                    protected Resource getResource(String path, Resource location) throws IOException {
                        Resource found = super.getResource(path, location);
                        if (found != null) {
                            return found;
                        }
                        if (path.startsWith("api/") || path.startsWith("actuator/")) {
                            return null;
                        }
                        return new FileSystemResource(Path.of(props.staticDir(), "index.html"));
                    }
                });
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        if (props.staticDir() != null && !props.staticDir().isBlank()) {
            registry.addViewController("/").setViewName("forward:/index.html");
        }
    }
}
