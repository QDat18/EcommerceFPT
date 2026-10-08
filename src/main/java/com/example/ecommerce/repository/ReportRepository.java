package com.example.ecommerce.repository;

import com.example.ecommerce.dto.response.ReportDto;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class ReportRepository {
    private final JdbcTemplate jdbcTemplate;

    public BigDecimal findTotalRevenue() {
        BigDecimal totalRevenue = jdbcTemplate.queryForObject(
                "SELECT COALESCE(SUM(total_amount), 0.0) FROM orders WHERE status = 'COMPLETED'",
                BigDecimal.class
        );
        return totalRevenue;
    }

    public Long countOrders() {
        Long totalOrders = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM orders",
                Long.class
        );
        return totalOrders;
    }

    public Long countPendingOrders() {
        Long pendingOrders = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM orders WHERE status = 'PENDING'",
                Long.class
        );
        return pendingOrders;
    }

    public List<ReportDto.DailyRevenueDto> findDailyRevenue() {
        String dailyRevenueSql = "SELECT to_char(created_at, 'MM/DD') as dt, SUM(total_amount) as revenue " +
                "FROM orders " +
                "WHERE status = 'COMPLETED' AND created_at >= NOW() - INTERVAL '7 days' " +
                "GROUP BY to_char(created_at, 'MM/DD'), CAST(created_at AS DATE) " +
                "ORDER BY CAST(created_at AS DATE) ASC";

        List<ReportDto.DailyRevenueDto> dailyRevenue = jdbcTemplate.query(
                dailyRevenueSql,
                (rs, rowNum) -> new ReportDto.DailyRevenueDto(
                        rs.getString("dt"),
                        rs.getBigDecimal("revenue")
                )
        );
        return dailyRevenue;
    }

    public List<ReportDto.LowStockProductDto> findLowStockProducts() {
        String lowStockSql = "SELECT id, name, stock FROM product WHERE stock <= 5 ORDER BY stock ASC LIMIT 10";
        List<ReportDto.LowStockProductDto> lowStockProducts = jdbcTemplate.query(
                lowStockSql,
                (rs, rowNum) -> new ReportDto.LowStockProductDto(
                        rs.getLong("id"),
                        rs.getString("name"),
                        rs.getInt("stock")
                )
        );
        return lowStockProducts;
    }
}
