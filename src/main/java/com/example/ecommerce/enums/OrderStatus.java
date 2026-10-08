package com.example.ecommerce.enums;

public enum OrderStatus {
    PENDING,        // Đơn hàng mới tạo, đang chờ Product Owner / Quản trị viên duyệt
    AWAITING_PAYMENT,
    PAID,
    CONFIRMED,      // Product Owner / Quản trị viên đã phê duyệt đơn
    REJECTED,       // Product Owner từ chối phê duyệt (đơn bị từ chối)
    RETURNED,       // Product Owner trả lại đơn (yêu cầu khách hàng sửa đổi/bổ sung thông tin)
    COMPLETED,      // Đơn hàng đã hoàn thành giao dịch
    CANCELLED       // Đơn hàng đã bị hủy (do người dùng hoặc hệ thống hết hạn)
}
