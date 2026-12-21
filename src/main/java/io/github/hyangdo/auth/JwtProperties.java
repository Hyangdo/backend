package io.github.hyangdo.auth;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("hyangdo.jwt")
record JwtProperties(String secret, Duration expiry) {}
