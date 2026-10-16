'use client';
import { Button, Result } from 'antd';
export default function ErrorPage({ reset }: { reset: () => void }) {
  return <Result status="error" title="Không tải được trang" extra={<Button onClick={reset}>Thử lại</Button>} />;
}
