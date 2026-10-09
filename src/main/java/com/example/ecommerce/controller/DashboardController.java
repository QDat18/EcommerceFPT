package com.example.ecommerce.controller;
import com.example.ecommerce.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.Map;
@RestController @RequiredArgsConstructor @PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
public class DashboardController {
    private final DashboardService dashboard;
    @GetMapping("/api/admin/dashboard")
    public Map<String,Object> get(@RequestParam(required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue="parallel") String mode) {
        return dashboard.get(date==null?LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")):date,mode);
    }
}
