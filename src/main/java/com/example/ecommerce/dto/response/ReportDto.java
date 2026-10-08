package com.example.ecommerce.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportDto {
    private BigDecimal totalRevenue;
    private long totalOrders;
    private long pendingOrders;
    private List<DailyRevenueDto> dailyRevenue;
    private List<LowStockProductDto> lowStockProducts;

    @Data
    @AllArgsConstructor
    public static class DailyRevenueDto {
        private String date;
        private BigDecimal revenue;
    }

    @Data
    @AllArgsConstructor
    public static class LowStockProductDto {
        private Long id;
        private String name;
        private int stock;
    }
}
