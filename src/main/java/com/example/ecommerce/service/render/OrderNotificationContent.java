package com.example.ecommerce.service.render;

import com.example.ecommerce.entity.Order;
import com.example.ecommerce.enums.OrderStatus;
import org.springframework.stereotype.Component;

@Component
public class OrderNotificationContent {
    public Content render(Order order, OrderStatus status) {
        String title = switch (status) {
            case PENDING -> "Đã đặt hàng thành công";
            case CONFIRMED -> "Đơn hàng đã được xác nhận";
            case REJECTED -> "Đơn hàng bị từ chối";
            case CANCELLED -> "Đơn hàng đã bị hủy";
            default -> throw new IllegalArgumentException("Unsupported notification status: " + status);
        };
        String message = title + " · Đơn hàng #" + order.getId() + ".";
        String subject = title + " #" + order.getId();
        String body = "Xin chào " + order.getCustomer().getName() + ",\n\n" + message
                + "\nBạn có thể xem chi tiết đơn hàng trong tài khoản của mình.\n\nAtelier";
        return new Content(title, message, subject, body);
    }

    public record Content(String title, String message, String subject, String body) {}
}
