package com.relodoc.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.*;
import com.relodoc.user.*;

import jakarta.servlet.http.Cookie;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import java.nio.file.*;
import java.util.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class IntegrationTestSupport {
    protected static final String ORIGIN = "http://localhost:3000";
    protected static final String PASSWORD = "Testing Password 42!";
    protected static final byte[] PDF =
            "%PDF-1.4\n1 0 obj <</Type /Catalog>> endobj\n%%EOF"
                    .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    private static final Path STORAGE = temporaryStorage();

    private static Path temporaryStorage() {
        try {
            Path p = Files.createTempDirectory("relodoc-it-");
            Runtime.getRuntime()
                    .addShutdownHook(
                            new Thread(
                                    () -> {
                                        try (var files = Files.walk(p)) {
                                            files.sorted(Comparator.reverseOrder())
                                                    .forEach(
                                                            f -> {
                                                                try {
                                                                    Files.deleteIfExists(f);
                                                                } catch (
                                                                        java.io.IOException
                                                                                ignored) {
                                                                }
                                                            });
                                        } catch (java.io.IOException ignored) {
                                        }
                                    }));
            return p;
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static final class Database {
        static final PostgreSQLContainer<?> CONTAINER = start();

        static PostgreSQLContainer<?> start() {
            var c =
                    new PostgreSQLContainer<>("postgres:17-bookworm")
                            .withDatabaseName("relodoc_test")
                            .withUsername("relodoc_bootstrap")
                            .withPassword("test-bootstrap-password")
                            .withEnv("DB_APP_USER", "relodoc_app")
                            .withEnv("DB_APP_PASSWORD", "test-app-password")
                            .withEnv("DB_MIGRATION_USER", "relodoc_migrator")
                            .withEnv("DB_MIGRATION_PASSWORD", "test-migration-password")
                            .withCopyFileToContainer(
                                    MountableFile.forHostPath(
                                            Path.of("../docker/postgres/01-init-roles.sh")
                                                    .toAbsolutePath()),
                                    "/docker-entrypoint-initdb.d/01-init-roles.sh");
            c.start();
            return c;
        }
    }

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry r) {
        String external = System.getProperty("relodoc.test.jdbc-url");
        String url = external != null ? external : Database.CONTAINER.getJdbcUrl();
        if (!url.contains("test"))
            throw new IllegalArgumentException(
                    "Integration tests require a dedicated database with test in its name");
        r.add("spring.datasource.url", () -> url);
        r.add(
                "spring.datasource.username",
                () -> System.getProperty("relodoc.test.user", "relodoc_app"));
        r.add(
                "spring.datasource.password",
                () -> System.getProperty("relodoc.test.password", "test-app-password"));
        r.add("spring.flyway.url", () -> url);
        r.add(
                "spring.flyway.user",
                () -> System.getProperty("relodoc.test.migration-user", "relodoc_migrator"));
        r.add(
                "spring.flyway.password",
                () ->
                        System.getProperty(
                                "relodoc.test.migration-password", "test-migration-password"));
        r.add("app.storage.root", () -> STORAGE.toString());
    }

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected UserRepository users;
    @Autowired protected com.relodoc.template.RequirementTemplateRepository fixtureTemplates;
    @Autowired protected PasswordEncoder passwords;
    @Autowired protected PlatformTransactionManager transactions;

    protected JsonNode body(MvcResult r) throws Exception {
        return json.readTree(r.getResponse().getContentAsByteArray());
    }

    protected Cookie cookie(MvcResult r, String name) {
        Cookie c = r.getResponse().getCookie(name);
        if (c != null) return c;
        return r.getResponse().getHeaders("Set-Cookie").stream()
                .filter(s -> s.startsWith(name + "="))
                .findFirst()
                .map(s -> new Cookie(name, s.substring(name.length() + 1).split(";", 2)[0]))
                .orElseThrow();
    }

    protected MvcResult auth(String path, Object data, Cookie refresh) throws Exception {
        MvcResult csrf =
                mvc.perform(get("/api/v1/auth/csrf").servletPath("/api/v1/auth/csrf"))
                        .andExpect(status().isOk())
                        .andReturn();
        var request =
                post("/api/v1/auth/" + path)
                        .servletPath("/api/v1/auth/" + path)
                        .header("Origin", ORIGIN)
                        .header("X-XSRF-TOKEN", body(csrf).get("token").asText())
                        .cookie(cookie(csrf, "XSRF-TOKEN"));
        if (refresh != null) request.cookie(refresh);
        if (data != null)
            request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(data));
        return mvc.perform(request).andReturn();
    }

    protected record Session(String access, Cookie refresh, UUID id) {
        public Session {}
    }

    protected Session register() throws Exception {
        MvcResult r =
                auth(
                        "register",
                        Map.of(
                                "email",
                                UUID.randomUUID() + "@relodoc.test",
                                "password",
                                PASSWORD,
                                "displayName",
                                "Test user"),
                        null);
        org.assertj.core.api.Assertions.assertThat(r.getResponse().getStatus()).isEqualTo(201);
        JsonNode b = body(r);
        return new Session(
                b.get("accessToken").asText(),
                cookie(r, "relodoc_refresh"),
                UUID.fromString(b.get("user").get("id").asText()));
    }

    protected Session admin() throws Exception {
        String email = UUID.randomUUID() + "@relodoc.test";
        new TransactionTemplate(transactions)
                .executeWithoutResult(
                        s ->
                                users.saveAndFlush(
                                        new User(
                                                email,
                                                passwords.encode(PASSWORD),
                                                "Expert",
                                                UserRole.ADMIN)));
        MvcResult r = auth("login", Map.of("email", email, "password", PASSWORD), null);
        org.assertj.core.api.Assertions.assertThat(r.getResponse().getStatus()).isEqualTo(200);
        return new Session(
                body(r).get("accessToken").asText(),
                cookie(r, "relodoc_refresh"),
                UUID.fromString(body(r).get("user").get("id").asText()));
    }

    protected JsonNode createCase(Session u) throws Exception {
        UUID templateId =
                new TransactionTemplate(transactions)
                        .execute(
                                status -> {
                                    var template =
                                            new com.relodoc.template.RequirementTemplate(
                                                    "AT",
                                                    "Isolated test template",
                                                    "",
                                                    users.getReferenceById(u.id()));
                                    template.replaceItems(
                                            java.util.List.of(
                                                    new com.relodoc.template.TemplateItem(
                                                            "Passport", "", 1, true, true, true),
                                                    new com.relodoc.template.TemplateItem(
                                                            "Supporting documents",
                                                            "",
                                                            2,
                                                            true,
                                                            true,
                                                            false),
                                                    new com.relodoc.template.TemplateItem(
                                                            "Manual step",
                                                            "",
                                                            3,
                                                            true,
                                                            false,
                                                            false)));
                                    template.publish();
                                    return fixtureTemplates.saveAndFlush(template).getId();
                                });
        return body(
                mvc.perform(
                                post("/api/v1/cases")
                                        .header("Authorization", "Bearer " + u.access())
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(
                                                json.writeValueAsBytes(
                                                        Map.of(
                                                                "title",
                                                                "Move",
                                                                "templateId",
                                                                templateId))))
                        .andExpect(status().isCreated())
                        .andReturn());
    }

    protected MvcResult upload(Session u, String item, byte[] bytes, String mime) throws Exception {
        return mvc.perform(
                        multipart("/api/v1/checklist-items/" + item + "/documents")
                                .file(new MockMultipartFile("file", "scan.pdf", mime, bytes))
                                .param(
                                        "expiresOn",
                                        java.time.LocalDate.now(java.time.Clock.systemUTC())
                                                .plusDays(60)
                                                .toString())
                                .header("Authorization", "Bearer " + u.access()))
                .andReturn();
    }
}
