package com.example.ecommerce.entity;
import jakarta.persistence.*;
import lombok.Getter;
/** Read-only projection used to scope paged order queries. Workflow writes use JDBC under the order lock. */
@Entity @Table(name="order_category_approval") @Getter @org.hibernate.annotations.Immutable
public class OrderCategoryApprovalScope {
    @Id private Long id;
    @Column(name="order_id") private Long orderId;
    @Column(name="assigned_user_id") private Long assignedUserId;
}
