package com.example.ecommerce.entity;

import com.example.ecommerce.enums.OrderStatus;
import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity @Table(name="order_status_history") @Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class OrderStatusHistory {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch=FetchType.LAZY) @JoinColumn(name="order_id",nullable=false) private Order order;
    @Enumerated(EnumType.STRING) private OrderStatus previousStatus;
    @Enumerated(EnumType.STRING) private OrderStatus newStatus;
    private String reason;
    private String changedBy;
    private Instant createdAt;
}
