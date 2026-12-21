package com.relodoc.workspace;

import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class GuestReadSecurity {
    @Bean
    @Order(1)
    public SecurityFilterChain guestReadChain(HttpSecurity http) throws Exception {
        return http.securityMatcher("/api/v1/shared/**")
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                .formLogin(c -> c.disable())
                .httpBasic(c -> c.disable())
                .logout(c -> c.disable())
                .authorizeHttpRequests(
                        a ->
                                a.requestMatchers(
                                                HttpMethod.GET,
                                                "/api/v1/shared/case",
                                                "/api/v1/shared/documents/*/content")
                                        .permitAll()
                                        .anyRequest()
                                        .denyAll())
                .build();
    }
}
