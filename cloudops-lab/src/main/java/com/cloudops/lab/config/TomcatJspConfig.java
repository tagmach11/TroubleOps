package com.cloudops.lab.config;

import org.apache.catalina.webresources.DirResourceSet;
import org.apache.catalina.webresources.StandardRoot;
import org.springframework.boot.web.embedded.tomcat.TomcatServletWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;

@Configuration
public class TomcatJspConfig {

    @Bean
    public WebServerFactoryCustomizer<TomcatServletWebServerFactory> jspDocumentRootCustomizer() {
        return factory -> factory.addContextCustomizers(context -> {
            File webapp = resolveWebappDir();
            if (webapp.exists()) {
                // Dev-only: reload JSP from src/main/webapp without shadowing /css, /js from classpath:/static/
                StandardRoot resources = new StandardRoot(context);
                resources.addPreResources(
                        new DirResourceSet(resources, "/WEB-INF/views",
                                webapp.getAbsolutePath() + "/WEB-INF/views/", "/"));
                context.setResources(resources);
            }
        });
    }

    private File resolveWebappDir() {
        File fromCwd = new File("src/main/webapp");
        if (fromCwd.isDirectory()) {
            return fromCwd;
        }
        return new File("cloudops-lab/src/main/webapp");
    }
}
