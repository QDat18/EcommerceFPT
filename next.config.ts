import type { NextConfig } from 'next';

const backend = new URL(process.env.BE_API_URL ?? 'http://localhost:8080');
if (!['http:', 'https:'].includes(backend.protocol)) {
  throw new Error('BE_API_URL phải là địa chỉ HTTP hoặc HTTPS.');
}
const origin = backend.origin;
const config: NextConfig = {
  reactStrictMode: true,
  turbopack: { root: process.cwd() },
  async rewrites() {
    return [
      
      { source: '/mock-payment/:path*', destination: `${origin}/mock-payment/:path*` },
    ];
  },
};
export default config;
