'use client';
import Link from 'next/link';
import { Result } from 'antd';
export default function NotFound() {
  return <Result status="404" title="Không tìm thấy trang" extra={<Link href="/admin/products">Về trang sản phẩm</Link>} />;
}
