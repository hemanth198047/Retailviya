package com.retailviya.platform;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app")
public record AppProperties(String productName, String storageDir, String staticDir, boolean cookieSecure,
                            boolean allowRegistration, int sessionHours, String supportContact,
                            java.util.List<String> publicLanguages) {
}
