package com.relodoc.security;

import com.relodoc.common.web.ProblemResponseWriter;
import com.relodoc.user.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain filterChain(
            HttpSecurity http,
            JwtService jwt,
            UserRepository users,
            CorsProperties properties,
            ProblemResponseWriter writer,
            RestAuthenticationEntryPoint entryPoint,
            RestAccessDeniedHandler deniedHandler,
            @Value("${springdoc.api-docs.enabled:true}") boolean docsEnabled)
            throws Exception {
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookieCustomizer(
                cookie -> cookie.path("/").secure(properties.cookieSecure()).sameSite("Lax"));
        http.cors(cors -> cors.configurationSource(corsConfigurationSource(properties)))
                .csrf(
                        csrf ->
                                csrf.csrfTokenRepository(csrfRepository)
                                        .csrfTokenRequestHandler(
                                                new CsrfTokenRequestAttributeHandler())
                                        .requireCsrfProtectionMatcher(
                                                request ->
                                                        request.getServletPath()
                                                                        .startsWith("/api/v1/auth/")
                                                                && !List.of(
                                                                                "GET", "HEAD",
                                                                                "OPTIONS")
                                                                        .contains(
                                                                                request
                                                                                        .getMethod())))
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(cache -> cache.disable())
                .formLogin(form -> form.disable())
                .httpBasic(basic -> basic.disable())
                .logout(logout -> logout.disable())
                .exceptionHandling(
                        errors ->
                                errors.authenticationEntryPoint(entryPoint)
                                        .accessDeniedHandler(deniedHandler))
                .authorizeHttpRequests(
                        authorize -> {
                            authorize
                                    .requestMatchers(
                                            HttpMethod.GET,
                                            "/actuator/health",
                                            "/actuator/health/liveness",
                                            "/actuator/health/readiness")
                                    .permitAll();
                            authorize
                                    .requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf")
                                    .permitAll();
                            authorize
                                    .requestMatchers(
                                            HttpMethod.POST,
                                            "/api/v1/auth/demo",
                                            "/api/v1/auth/register",
                                            "/api/v1/auth/login",
                                            "/api/v1/auth/refresh",
                                            "/api/v1/auth/logout")
                                    .permitAll();
                            if (docsEnabled) {
                                authorize
                                        .requestMatchers(
                                                "/v3/api-docs/**",
                                                "/swagger-ui/**",
                                                "/swagger-ui.html")
                                        .permitAll();
                            }
                            authorize.requestMatchers("/api/v1/admin/**").hasRole("ADMIN");
                            authorize.requestMatchers("/api/v1/**").hasAnyRole("USER", "ADMIN");
                            authorize
                                    .dispatcherTypeMatchers(jakarta.servlet.DispatcherType.ERROR)
                                    .permitAll();
                            authorize.anyRequest().denyAll();
                        })
                .addFilterBefore(
                        new JwtAuthenticationFilter(jwt, users, properties, writer),
                        UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    private CorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(
                List.of("Authorization", "Content-Type", "X-XSRF-TOKEN", "If-Match"));
        cors.setExposedHeaders(List.of("Content-Disposition", "ETag"));
        cors.setAllowCredentials(true);
        cors.setMaxAge(600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/v1/**", cors);
        return source;
    }
}
