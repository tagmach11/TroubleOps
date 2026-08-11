package com.cloudops.lab.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CloudOpsProperties {

    private final boolean devMode;

    public CloudOpsProperties(@Value("${cloudops.dev-mode:false}") boolean devMode) {
        this.devMode = devMode;
    }

    public boolean isDevMode() {
        return devMode;
    }
}
