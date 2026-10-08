package com.example.ecommerce.repository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
@Repository
public class DashboardRepository {
    private final JdbcTemplate jdbc;
    private static final String PAID="status IN ('PAID','CONFIRMED','COMPLETED')";
    public DashboardRepository(DataSource source) { jdbc=new JdbcTemplate(source); jdbc.setQueryTimeout(2); }
    private Timestamp start(LocalDate date) { return Timestamp.valueOf(LocalDateTime.ofInstant(date.atStartOfDay(ZoneId.of("Asia/Ho_Chi_Minh")).toInstant(),ZoneOffset.UTC)); }
    public BigDecimal revenueToday(LocalDate date) {
        return jdbc.queryForObject("SELECT COALESCE(sum(total_amount),0) FROM orders WHERE "+PAID+" AND paid_at>=? AND paid_at<?",BigDecimal.class,start(date),start(date.plusDays(1)));
    }
    public Map<String,Long> orderCountByStatus() {
        Map<String,Long> result=new LinkedHashMap<>();
        for(String status:List.of("PENDING","AWAITING_PAYMENT","PAID","CONFIRMED","COMPLETED","CANCELLED")) result.put(status,0L);
        jdbc.query("SELECT status,count(*) AS count FROM orders GROUP BY status",rs->{ String status=rs.getString(1); if(result.containsKey(status)) result.put(status,rs.getLong(2)); });
        return result;
    }
    public List<TopProduct> top5Products(LocalDate date) {
        return jdbc.query("""
            SELECT p.id,p.name,sum(i.quantity) AS sold FROM order_item i JOIN orders o ON o.id=i.order_id JOIN product p ON p.id=i.product_id
            WHERE o.status IN ('PAID','CONFIRMED','COMPLETED') AND o.paid_at>=? AND o.paid_at<?
            GROUP BY p.id,p.name ORDER BY sold DESC,p.id ASC LIMIT 5
            """,(r,n)->new TopProduct(r.getLong(1),r.getString(2),r.getLong(3)),start(date.minusDays(29)),start(date.plusDays(1)));
    }
    public List<LowStock> lowStockProducts() {
        return jdbc.query("SELECT id,name,stock FROM product WHERE status='ACTIVE' AND stock<=5 ORDER BY stock,id",(r,n)->new LowStock(r.getLong(1),r.getString(2),r.getInt(3)));
    }
    public record TopProduct(Long productId,String name,long quantitySold) {}
    public record LowStock(Long productId,String name,int stock) {}
}
