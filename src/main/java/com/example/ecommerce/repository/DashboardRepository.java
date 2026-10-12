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
    private static final String PO_ITEM="EXISTS(SELECT 1 FROM order_category_approval g WHERE g.order_id=o.id AND g.category_id IS NOT DISTINCT FROM i.category_id_snapshot AND g.assigned_user_id=?)";
    public BigDecimal revenueTodayForPO(LocalDate date,Long userId){return jdbc.queryForObject("SELECT COALESCE(round(sum(i.subtotal*o.total_amount/NULLIF((SELECT sum(a.subtotal) FROM order_item a WHERE a.order_id=o.id),0)),2),0) FROM order_item i JOIN orders o ON o.id=i.order_id WHERE o.status IN ('PAID','CONFIRMED','COMPLETED') AND o.paid_at>=? AND o.paid_at<? AND "+PO_ITEM,BigDecimal.class,start(date),start(date.plusDays(1)),userId);}
    public Map<String,Long> orderCountByStatusForPO(Long userId){
        Map<String,Long> result=new LinkedHashMap<>();for(String status:List.of("PENDING","AWAITING_PAYMENT","PAID","CONFIRMED","COMPLETED","CANCELLED"))result.put(status,0L);
        jdbc.query("SELECT o.status,count(*) FROM orders o WHERE EXISTS(SELECT 1 FROM order_category_approval g WHERE g.order_id=o.id AND g.assigned_user_id=?) GROUP BY o.status",rs->{String status=rs.getString(1);if(result.containsKey(status))result.put(status,rs.getLong(2));},userId);
        return result;
    }
    public List<TopProduct> top5ProductsForPO(LocalDate date,Long userId){return jdbc.query("SELECT p.id,p.name,sum(i.quantity) sold FROM order_item i JOIN orders o ON o.id=i.order_id JOIN product p ON p.id=i.product_id WHERE o.status IN ('PAID','CONFIRMED','COMPLETED') AND o.paid_at>=? AND o.paid_at<? AND "+PO_ITEM+" GROUP BY p.id,p.name ORDER BY sold DESC,p.id LIMIT 5",(r,n)->new TopProduct(r.getLong(1),r.getString(2),r.getLong(3)),start(date.minusDays(29)),start(date.plusDays(1)),userId);}
    public List<LowStock> lowStockProductsForPO(Long userId){return jdbc.query("SELECT p.id,p.name,p.stock FROM product p JOIN category_manager m ON m.category_id=p.category_id WHERE m.user_id=? AND p.status='ACTIVE' AND p.stock<=5 ORDER BY p.stock,p.id",(r,n)->new LowStock(r.getLong(1),r.getString(2),r.getInt(3)),userId);}
    public record LowStock(Long productId,String name,int stock) {}
}
