package com.codewalnut.searchhub.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "searchhub.jwt")
public record JwtProperties(String secret) {
}
