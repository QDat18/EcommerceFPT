import type { Metadata } from 'next';
import { AntdRegistry } from '@ant-design/nextjs-registry';
import { Providers } from '@/lib/providers';
import './globals.scss';

export const metadata: Metadata = { title: 'iStore | Hệ sinh thái Apple chính hãng', description: 'Cửa hàng phân phối thiết bị và phụ kiện Apple cao cấp' };
export default function RootLayout({ children }: Readonly<{ children: React.ReactNode }>) {
  return <html lang="vi"><body><AntdRegistry><Providers>{children}</Providers></AntdRegistry></body></html>;
}
