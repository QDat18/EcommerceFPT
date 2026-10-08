package com.example.ecommerce.controller;

import com.example.ecommerce.dto.response.ReportDto;
import com.example.ecommerce.service.ReportService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
@PreAuthorize("hasAnyRole('ADMIN', 'PRODUCT_OWNER')")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/dashboard")
    public ReportDto getDashboardReport() {
        return reports.getDashboardReport();
    }
}
