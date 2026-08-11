package com.cloudops.lab;

import com.cloudops.lab.config.CloudOpsSecurityProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;

@SpringBootApplication
@EnableConfigurationProperties(CloudOpsSecurityProperties.class)
public class CloudOpsLabApplication extends SpringBootServletInitializer {

    @Override
    protected SpringApplicationBuilder configure(SpringApplicationBuilder builder) {
        return builder.sources(CloudOpsLabApplication.class);
    }

    public static void main(String[] args) {
        SpringApplication.run(CloudOpsLabApplication.class, args);
    }
}
