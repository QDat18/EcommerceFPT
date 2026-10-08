package com.example.ecommerce.controller;
import com.example.ecommerce.repository.ReportDefinitionRepository;
import com.example.ecommerce.service.JasperReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController @RequestMapping("/api/reports") @RequiredArgsConstructor @PreAuthorize("hasRole('ADMIN')")
public class RevenueReportController {
    private final ReportDefinitionRepository definitions;
    private final JasperReportService reports;
    @GetMapping("/{code}") public ReportDefinitionRepository.Definition definition(@PathVariable String code) { return definitions.find(code); }
    @PostMapping("/{code}/export") public ResponseEntity<byte[]> export(@PathVariable String code,@RequestBody Request request) {
        var report=reports.export(code,request.format(),request.params());
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(report.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=\""+report.filename()+"\"").body(report.bytes());
    }
    public record Request(String format,Map<String,Object> params) {}
}
