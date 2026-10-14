package com.example.ecommerce.service;

import com.example.ecommerce.enums.Role;
import com.example.ecommerce.exception.*;
import com.example.ecommerce.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service @RequiredArgsConstructor
public class CategoryManagerService {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final CategoryRepository categories;

    public record Assignment(Long categoryId,String categoryName,Long userId,String username) {}
    public record Account(Long userId,String username,String role,String status) {}
    public record ManagedCategory(Long id,String name,String slug,String status,Integer displayOrder,Long productCount,Long pendingGroupCount) {}
    public record UserDetailDto(
        Long id,
        String username,
        String role,
        String status,
        Long customerId,
        String customerName,
        String customerEmail,
        String customerPhone,
        List<String> managedCategories,
        java.time.LocalDateTime createdAt
    ) {}

    @Transactional(readOnly=true)
    public List<UserDetailDto> listUsers() {
        var assignments = list();
        Map<Long, List<String>> userCategories = new HashMap<>();
        for (var a : assignments) {
            if (a.userId() != null) {
                userCategories.computeIfAbsent(a.userId(), k -> new ArrayList<>()).add(a.categoryName());
            }
        }
        String sql = """
            SELECT u.id, u.username, u.role, u.status, u.created_at,
                   c.id AS customer_id, c.name AS customer_name, c.email AS customer_email, c.phone AS customer_phone
            FROM users u
            LEFT JOIN customer c ON c.user_id = u.id
            ORDER BY u.id ASC
            """;
        return jdbc.query(sql, (rs, rowNum) -> {
            Long userId = rs.getLong("id");
            List<String> cats = userCategories.getOrDefault(userId, List.of());
            java.sql.Timestamp ts = rs.getTimestamp("created_at");
            return new UserDetailDto(
                userId,
                rs.getString("username"),
                rs.getString("role"),
                rs.getString("status"),
                rs.getObject("customer_id", Long.class),
                rs.getString("customer_name"),
                rs.getString("customer_email"),
                rs.getString("customer_phone"),
                cats,
                ts != null ? ts.toLocalDateTime() : null
            );
        });
    }

    @Transactional
    public UserDetailDto updateRole(Long userId, Role newRole, String actor) {
        var admin = users.findByUsername(actor).orElseThrow(() -> new AccessDeniedException("Vui lòng đăng nhập."));
        if (admin.getRole() != Role.ADMIN || !"ACTIVE".equals(admin.getStatus())) {
            throw new AccessDeniedException("Chỉ ADMIN ACTIVE được thay đổi quyền người dùng.");
        }
        var targetUser = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng với ID: " + userId));

        if (targetUser.getId().equals(admin.getId()) && newRole != Role.ADMIN) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "CANNOT_DEMOTE_SELF", "Không thể tự hạ quyền của chính tài khoản đang đăng nhập.");
        }

        targetUser.setRole(newRole);
        users.saveAndFlush(targetUser);

        if (newRole != Role.PRODUCT_OWNER) {
            jdbc.update("DELETE FROM category_manager WHERE user_id=?", userId);
        }

        jdbc.update("INSERT INTO category_assignment_audit(user_id, assigned_by, category_ids) VALUES(?, ?, ?)",
            userId, admin.getId(), "[ROLE_CHANGED_TO_" + newRole.name() + "]");

        return listUsers().stream().filter(u -> u.id().equals(userId)).findFirst().orElseThrow();
    }

    @Transactional
    public UserDetailDto updateStatus(Long userId, String status, String actor) {
        var admin = users.findByUsername(actor).orElseThrow(() -> new AccessDeniedException("Vui lòng đăng nhập."));
        if (admin.getRole() != Role.ADMIN || !"ACTIVE".equals(admin.getStatus())) {
            throw new AccessDeniedException("Chỉ ADMIN ACTIVE được thay đổi trạng thái người dùng.");
        }
        var targetUser = users.findById(userId).orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng."));
        if (targetUser.getId().equals(admin.getId()) && "INACTIVE".equals(status)) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "CANNOT_DEACTIVATE_SELF", "Không thể tự vô hiệu hóa tài khoản của chính mình.");
        }
        targetUser.setStatus(status);
        users.saveAndFlush(targetUser);
        return listUsers().stream().filter(u -> u.id().equals(userId)).findFirst().orElseThrow();
    }

    @Transactional(readOnly=true)
    public List<ManagedCategory> mine(){
        Long userId=currentPO();if(userId==null)throw new AccessDeniedException("Chỉ PO được xem phân công của chính mình.");
        return jdbc.query("SELECT c.*, (SELECT count(*) FROM product p WHERE p.category_id=c.id) products, (SELECT count(*) FROM order_category_approval g JOIN orders o ON o.id=g.order_id WHERE g.category_id=c.id AND g.assigned_user_id=? AND g.status='PENDING' AND o.status='PENDING') pending_groups FROM category c JOIN category_manager m ON m.category_id=c.id WHERE m.user_id=? ORDER BY c.display_order,c.id",(r,n)->new ManagedCategory(r.getLong("id"),r.getString("name"),r.getString("slug"),r.getString("status"),r.getInt("display_order"),r.getLong("products"),r.getLong("pending_groups")),userId,userId);
    }
    @Transactional(readOnly=true)
    public List<Account> accounts(){return jdbc.query("SELECT id,username,role,status FROM users ORDER BY id",(r,n)->new Account(r.getLong(1),r.getString(2),r.getString(3),r.getString(4)));}
    @Transactional(readOnly=true)
    public List<Assignment> list(){return jdbc.query("SELECT c.id,c.name,m.user_id,u.username FROM category c LEFT JOIN category_manager m ON m.category_id=c.id LEFT JOIN users u ON u.id=m.user_id ORDER BY c.display_order,c.id",(r,n)->new Assignment(r.getLong(1),r.getString(2),r.getObject(3,Long.class),r.getString(4)));}

    @Transactional
    public List<Assignment> assign(Long userId,List<Long> categoryIds,String actor){
        var admin=users.findByUsername(actor).orElseThrow(()->new AccessDeniedException("Vui lòng đăng nhập."));
        if(admin.getRole()!=Role.ADMIN||!"ACTIVE".equals(admin.getStatus()))throw new AccessDeniedException("Chỉ ADMIN ACTIVE được phân công PO.");
        // Serializes replacement assignments, including overlapping categories and role changes.
        jdbc.execute("SELECT pg_advisory_xact_lock(72626001)");
        var user=users.findForAssignment(userId).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy userId."));
        if(user.getRole()!=Role.PRODUCT_OWNER||!"ACTIVE".equals(user.getStatus()))throw new BusinessRuleException(HttpStatus.BAD_REQUEST,"INVALID_PO_ACCOUNT","Chỉ tài khoản có vai trò PRODUCT_OWNER đang ACTIVE mới được phân công danh mục. Vui lòng cấp vai trò PO tại trang Phân quyền người dùng trước.");
        if(new HashSet<>(categoryIds).size()!=categoryIds.size())throw new BusinessRuleException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","categoryIds không được trùng.");
        for(Long id:categoryIds){
            var category=categories.findForAssignment(id).orElseThrow(()->new ResourceNotFoundException("Không tìm thấy category: "+id));
            if(!"ACTIVE".equals(category.getStatus()))throw new BusinessRuleException(HttpStatus.BAD_REQUEST,"CATEGORY_INACTIVE","Danh mục không còn hoạt động.");
            List<Long> existing=jdbc.queryForList("SELECT user_id FROM category_manager WHERE category_id=?",Long.class,id);
            if(!existing.isEmpty()&&!existing.getFirst().equals(userId))throw new BusinessRuleException(HttpStatus.CONFLICT,"CATEGORY_ALREADY_ASSIGNED","Danh mục #"+id+" đã được giao cho PO khác; gỡ phân công cũ trước.");
        }
        if(!categoryIds.isEmpty())user.setRole(Role.PRODUCT_OWNER);
        users.saveAndFlush(user);
        jdbc.update("DELETE FROM category_manager WHERE user_id=?",userId);
        for(Long id:categoryIds)jdbc.update("INSERT INTO category_manager(category_id,user_id) VALUES(?,?)",id,userId);
        jdbc.update("INSERT INTO category_assignment_audit(user_id,assigned_by,category_ids) VALUES(?,?,?)",userId,admin.getId(),categoryIds.toString());
        return list().stream().filter(a->userId.equals(a.userId())).toList();
    }
    public boolean manages(Long userId,Long categoryId){return categoryId!=null&&Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM category_manager WHERE user_id=? AND category_id=?)",Boolean.class,userId,categoryId));}
    public Long currentPO(){var auth=org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();if(auth==null)return null;var user=users.findByUsername(auth.getName()).orElse(null);return user!=null&&user.getRole()==Role.PRODUCT_OWNER?user.getId():null;}
    public List<Long> categoryIds(Long userId){return jdbc.queryForList("SELECT category_id FROM category_manager WHERE user_id=? ORDER BY category_id",Long.class,userId);}
    public boolean customerVisible(Long userId,Long customerId){return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM orders o JOIN order_category_approval g ON g.order_id=o.id WHERE o.customer_id=? AND g.assigned_user_id=?)",Boolean.class,customerId,userId));}
}
