package com.relodoc.telegram;

import com.relodoc.security.*;

import org.springframework.context.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.*;
import org.springframework.web.cors.*;

import java.util.List;

@Configuration
public class TelegramSecurityConfig {
    @Bean
    @Order(0)
    SecurityFilterChain telegramLogin(
            HttpSecurity http,
            CorsProperties p,
            RestAuthenticationEntryPoint entry,
            RestAccessDeniedHandler denied)
            throws Exception {
        var csrf = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrf.setCookieCustomizer(c -> c.path("/").secure(p.cookieSecure()).sameSite("Lax"));
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(p.allowedOrigins());
        cors.setAllowedMethods(List.of("POST", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Content-Type", "X-XSRF-TOKEN"));
        cors.setAllowCredentials(true);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        http.securityMatcher("/api/v1/auth/telegram")
                .cors(c -> c.configurationSource(source))
                .csrf(
                        c ->
                                c.csrfTokenRepository(csrf)
                                        .csrfTokenRequestHandler(
                                                new CsrfTokenRequestAttributeHandler()))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(c -> c.disable())
                .formLogin(c -> c.disable())
                .httpBasic(c -> c.disable())
                .logout(c -> c.disable())
                .exceptionHandling(
                        e -> e.authenticationEntryPoint(entry).accessDeniedHandler(denied))
                .authorizeHttpRequests(
                        a ->
                                a.requestMatchers(
                                                org.springframework.http.HttpMethod.POST,
                                                "/api/v1/auth/telegram")
                                        .permitAll()
                                        .anyRequest()
                                        .denyAll());
        return http.build();
    }
}
