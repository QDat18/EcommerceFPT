package com.example.ecommerce.service;

import com.example.ecommerce.dto.response.ReportDto;
import com.example.ecommerce.repository.ReportRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ReportService {
    private final ReportRepository reports;

    public ReportDto getDashboardReport() {
        BigDecimal totalRevenue = reports.findTotalRevenue();
        Long totalOrders = reports.countOrders();
        Long pendingOrders = reports.countPendingOrders();
        List<ReportDto.DailyRevenueDto> dailyRevenue = reports.findDailyRevenue();
        List<ReportDto.LowStockProductDto> lowStockProducts = reports.findLowStockProducts();
        return ReportDto.builder()
                .totalRevenue(totalRevenue)
                .totalOrders(totalOrders != null ? totalOrders : 0L)
                .pendingOrders(pendingOrders != null ? pendingOrders : 0L)
                .dailyRevenue(dailyRevenue)
                .lowStockProducts(lowStockProducts)
                .build();
    }
}
