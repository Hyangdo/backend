package io.github.hyangdo.common.api;

import java.io.IOException;

import io.github.hyangdo.auth.ActiveMemberJwtConverter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
class ApiSecurityConfig {

    // 보안 필터에서 거절된 요청은 MVC 예외 처리기에 도달하지 않는다.
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper,
            ActiveMemberJwtConverter memberConverter) {
        AuthenticationEntryPoint unauthorized = (request, response, ex) ->
                writeError(mapper, response, ErrorCode.UNAUTHORIZED);
        AccessDeniedHandler forbidden = (request, response, ex) ->
                writeError(mapper, response, ErrorCode.FORBIDDEN);
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/courses", "/api/courses/*",
                                "/api/place-posts", "/api/place-posts/*",
                                "/api/free-posts", "/api/free-posts/*", "/api/notices", "/api/notices/*").permitAll()
                        .requestMatchers("/api/notices", "/api/notices/*").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/regions", "/api/regions/sido",
                                "/api/regions/resolve", "/api/public-places").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/members/check-id").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/members").permitAll()
                        .anyRequest().authenticated())
                // 토큰은 Authorization 헤더로만 받으므로 세션과 CSRF 토큰을 쓰지 않는다.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .oauth2ResourceServer(jwt -> jwt
                        .jwt(config -> config.jwtAuthenticationConverter(memberConverter))
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .build();
    }

    private void writeError(ObjectMapper mapper, HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.getStatus());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), new ApiError(code));
    }
}
