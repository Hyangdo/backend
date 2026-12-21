package io.github.hyangdo.common.api;

import java.io.IOException;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
class ApiSecurityConfig {

    // 보안 필터에서 거절된 요청은 MVC 예외 처리기에 도달하지 않는다.
    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, ObjectMapper mapper) {
        var api = PathPatternRequestMatcher.withDefaults().matcher("/api/**");
        AuthenticationEntryPoint unauthorized = (request, response, ex) ->
                writeError(mapper, response, ErrorCode.UNAUTHORIZED);
        return http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.GET, "/api/courses", "/api/courses/*").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/regions", "/api/regions/sido",
                                "/api/regions/resolve", "/api/public-places").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(errors -> errors
                        .defaultAuthenticationEntryPointFor(unauthorized, api)
                        .defaultAccessDeniedHandlerFor((request, response, ex) ->
                                writeError(mapper, response, ErrorCode.FORBIDDEN), api))
                .formLogin(Customizer.withDefaults())
                .httpBasic(basic -> basic.authenticationEntryPoint(unauthorized))
                .build();
    }

    private void writeError(ObjectMapper mapper, HttpServletResponse response, ErrorCode code) throws IOException {
        response.setStatus(code.getStatus());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        mapper.writeValue(response.getOutputStream(), new ApiError(code));
    }
}
