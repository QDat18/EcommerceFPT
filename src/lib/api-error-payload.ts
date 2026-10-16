const fallback: Record<number, string> = {
  400: 'Dữ liệu gửi lên không hợp lệ.', 401: 'Vui lòng đăng nhập lại.',
  403: 'Bạn không có quyền thực hiện thao tác này.', 404: 'Không tìm thấy dữ liệu.',
  409: 'Dữ liệu vừa thay đổi. Vui lòng tải lại.', 500: 'Hệ thống gặp lỗi. Vui lòng thử lại.',
  502: 'Dịch vụ tạm thời không phản hồi.', 503: 'Hệ thống đang bận. Vui lòng thử lại.',
};
const reasons: Record<string, string> = {
  REQUIRED: 'Trường này bắt buộc.', INVALID_FORMAT: 'Định dạng không hợp lệ.',
  INVALID_RANGE: 'Khoảng giá trị không hợp lệ.', NOT_FOUND: 'Giá trị không tồn tại.',
};

export function normalizeApiPayload(status: number, body: unknown) {
  const data = body && typeof body === 'object' ? body as Record<string, unknown> : {};
  const fields: Record<string, string> = {};
  if (Array.isArray(data.errors)) {
    for (const item of data.errors) {
      if (item && typeof item === 'object' && typeof item.param === 'string') {
        fields[item.param] = reasons[String(item.reason)] ?? 'Giá trị không hợp lệ.';
      }
    }
  } else if (data.errors && typeof data.errors === 'object') {
    for (const [key, value] of Object.entries(data.errors)) {
      fields[key] = typeof value === 'string' ? value : 'Giá trị không hợp lệ.';
    }
  }
  const message = typeof data.message === 'string' ? data.message
    : fallback[status] ?? (status === 0 ? 'Không kết nối được máy chủ.' : 'Không thực hiện được thao tác.');
  return { message, fields, code: typeof data.code === 'string' ? data.code : undefined };
}
