package com.example.ecommerce.controller;

import com.example.ecommerce.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
public class DashboardController {

    private final DashboardService dashboard;
    private final com.example.ecommerce.service.CategoryManagerService managers;

    @GetMapping("/api/admin/dashboard")
    public Map<String, Object> get(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "parallel") String mode) {
        var day = date == null ? LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")) : date;
        var po = managers.currentPO();
        return po == null ? dashboard.get(day, mode) : dashboard.get(day, mode, po);
    }
}
