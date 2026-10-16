<!-- BEGIN:nextjs-agent-rules -->

## This is NOT the Next.js you know

This version has breaking changes — APIs, conventions, and file structure may all differ from your training data. Read the relevant guide in `node_modules/next/dist/docs/` (resolved from this file's directory; in monorepos the `next` package may not be visible from the repo root) before writing any code. Heed deprecation notices.

This block is written and re-added by `next dev` — verify at `node_modules/next/dist/server/lib/generate-agent-files.js`. Removing it from a diff only re-creates the uncommitted change; committing it with your work keeps the tree clean.

<!-- END:nextjs-agent-rules -->

## Dữ liệu nghiệp vụ — yêu cầu người dùng 09/10/2026

- Dev và production luôn gọi API backend thật qua BFF; backend đọc/ghi database.
- Không thêm MSW, mock/fixture/placeholder data hoặc fallback mẫu vào luồng ứng dụng. Dữ liệu rỗng/lỗi phải hiển thị empty/error/retry.
- Không truy cập DB trực tiếp từ FE và không đưa thông tin DB/secret vào browser.
- Màn chưa tích hợp giữ scaffold/chưa hoàn tất; không tạo số liệu giả để lấp giao diện.
- Fixture độc lập chỉ được dùng trong test logic; không dùng làm nguồn dữ liệu khi chạy ứng dụng.
- Ghi report trong ../plans/reports trước tích hợp, completion có bằng chứng API thật.
