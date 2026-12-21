package com.relodoc.auth;

import com.relodoc.auth.dto.TokenResponse;
import com.relodoc.user.UserRole;

import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/auth")
@ConditionalOnProperty(name = "app.demo.enabled", havingValue = "true")
public class DemoController {
    private final DemoService demo;
    private final AuthController auth;

    public DemoController(DemoService demo, AuthController auth) {
        this.demo = demo;
        this.auth = auth;
    }

    public record Request(@NotNull UserRole role) {}

    @PostMapping("/demo")
    public TokenResponse enter(@Valid @RequestBody Request request, HttpServletResponse response) {
        return auth.respond(demo.create(request.role()), response);
    }
}
