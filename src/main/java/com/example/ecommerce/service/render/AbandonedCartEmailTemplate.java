package com.example.ecommerce.service.render;

import org.springframework.stereotype.Component;

@Component
public class AbandonedCartEmailTemplate {
    public String render(String email) {
        return """
            <div style="font-family: Arial, sans-serif; max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 12px; overflow: hidden; color: #1e293b;">
                <div style="background-color: #0f172a; padding: 24px; text-align: center; color: #ffffff;">
                    <h2 style="margin: 0; font-size: 24px;">Ecommerce Store</h2>
                    <p style="margin: 8px 0 0 0; color: #94a3b8; font-size: 14px;">Bạn có sản phẩm chưa thanh toán trong giỏ hàng!</p>
                </div>
                <div style="padding: 32px; background-color: #ffffff;">
                    <p style="font-size: 16px;">Xin chào <strong>%s</strong>,</p>
                    <p style="font-size: 14px; line-height: 1.6; color: #475569;">
                        Chúng tôi nhận thấy bạn đã để lại một số sản phẩm tuyệt vời trong giỏ hàng mà chưa hoàn tất đặt hàng. Các sản phẩm này có thể sớm hết tồn kho!
                    </p>
                    <div style="background-color: #f8fafc; border-left: 4px solid #3b82f6; padding: 16px; margin: 24px 0; border-radius: 4px;">
                        <p style="margin: 0; font-weight: bold; color: #1e293b;">🎁 Ưu đãi đặc biệt dành riêng cho bạn:</p>
                        <p style="margin: 4px 0 0 0; font-size: 14px; color: #475569;">Nhập mã <strong style="color: #2563eb;">BACKTOSHOP</strong> khi thanh toán để nhận ngay ưu đãi hấp dẫn!</p>
                    </div>
                    <div style="text-align: center; margin-top: 32px;">
                        <a href="http://localhost:3000/cart" style="background-color: #2563eb; color: #ffffff; padding: 14px 28px; border-radius: 8px; text-decoration: none; font-weight: bold; display: inline-block;">Quay lại Giỏ hàng & Thanh toán</a>
                    </div>
                </div>
                <div style="background-color: #f1f5f9; padding: 16px; text-align: center; font-size: 12px; color: #64748b;">
                    Cảm ơn bạn đã lựa chọn cửa hàng của chúng tôi!
                </div>
            </div>
            """.formatted(email);
    }
}
