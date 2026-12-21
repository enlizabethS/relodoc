package com.relodoc.dashboard;

import com.relodoc.security.CurrentUser;
import com.relodoc.security.RelodocPrincipal;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/dashboard")
public class DashboardController {
    private final DashboardService s;

    public DashboardController(DashboardService s) {
        this.s = s;
    }

    @GetMapping
    public DashboardDtos.View get(@CurrentUser RelodocPrincipal u) {
        return s.get(u.id());
    }
}
