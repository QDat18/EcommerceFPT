import 'server-only';
import { createHash } from 'node:crypto';
import { NextRequest, NextResponse } from 'next/server';
import { loginSchema, registerFields } from './schema';
import type { TokenResponse } from './types';
const ACCESS = 'ec_access'; const REFRESH = 'ec_refresh';
const backend = new URL(process.env.BE_API_URL ?? 'http://localhost:8080');
const cookieOptions = { httpOnly: true, secure: process.env.NODE_ENV === 'production', sameSite: 'lax' as const, path: '/' };
function failure(status: number, message: string, code?: string) { return NextResponse.json({ status, message, code }, { status, headers: { 'Cache-Control': 'no-store' } }); }
function clear(response: NextResponse) { for (const name of [ACCESS, REFRESH]) response.cookies.set(name, '', { ...cookieOptions, maxAge: 0 }); return response; }
function lifetime(token: string, max: number) {
    try { const exp = JSON.parse(Buffer.from(token.split('.')[1], 'base64url').toString()).exp; return typeof exp === 'number' ? Math.max(0, Math.min(max, exp - Math.floor(Date.now() / 1000))) : max; } catch { return max; }
}
function setTokens(response: NextResponse, data: TokenResponse) {
    response.cookies.set(ACCESS, data.accessToken, { ...cookieOptions, maxAge: lifetime(data.accessToken, 900) });
    response.cookies.set(REFRESH, data.refreshToken, { ...cookieOptions, maxAge: lifetime(data.refreshToken, 604800) });
    return response;
}
function profile(data: TokenResponse) {
    return { userId: data.userId, customerId: data.customerId, username: data.username, role: data.role, fullName: data.fullName, email: data.email, phone: data.phone, status: data.status };
}
async function call(path: string, init: RequestInit = {}) {
    return fetch(new URL(path, backend.origin), { ...init, cache: 'no-store', redirect: 'manual', signal: AbortSignal.timeout(15_000) });
}
async function relay(response: Response) {
    const headers = new Headers({ 'Cache-Control': 'no-store' });
    for (const name of ['content-type', 'content-disposition', 'x-trace-id']) { const value = response.headers.get(name); if (value) headers.set(name, value); }
    // Do not expose backend redirects or server cookies through this boundary.
    if (response.status >= 300 && response.status < 400) return failure(502, 'Phản hồi máy chủ không hợp lệ.');
    return new NextResponse(response.status === 204 ? null : await response.arrayBuffer(), { status: response.status, headers });
}
const jsonHeaders = { 'Content-Type': 'application/json', Accept: 'application/json' };
const flights = new Map<string, Promise<{ response: Response; data?: TokenResponse }>>();
const keyOf = (token: string) => createHash('sha256').update(token).digest('hex');
async function rotate(token: string) {
    const key = keyOf(token); const existing = flights.get(key); if (existing) return existing;
    if (flights.size >= 1000) throw new Error('Refresh capacity reached');
    const pending = (async () => {
        const response = await call('/api/auth/refresh', { method: 'POST', headers: jsonHeaders, body: JSON.stringify({ refreshToken: token }) });
        const data = response.ok ? await response.clone().json() as TokenResponse : undefined;
        return { response, data };
    })();
    flights.set(key, pending);
    // Covers concurrent requests in this Next process, including requests arriving during cookie rotation.
    void pending.then(() => { const timer = setTimeout(() => flights.delete(key), 1500); timer.unref(); }, () => flights.delete(key));
    return pending;
}
function originAllowed(request: NextRequest) {
    const origin = request.headers.get('origin');
    const expected = process.env.APP_ORIGIN ?? request.nextUrl.protocol + '//' + request.headers.get('host');
    return origin === expected && request.headers.get('sec-fetch-site') !== 'cross-site';
}
export async function authRoute(request: NextRequest, action: string) {
    try {
        if (request.method !== 'GET' && !originAllowed(request)) return failure(403, 'Nguồn yêu cầu không hợp lệ.', 'CSRF_REJECTED');
        if (action === 'session' && request.method === 'GET' || action === 'refresh' && request.method === 'POST') {
            const token = request.cookies.get(REFRESH)?.value;
            if (!token) return clear(NextResponse.json({ user: null }, { headers: { 'Cache-Control': 'no-store' } }));
            const result = await rotate(token);
            if (!result.data) { const out = await relay(result.response.clone()); return result.response.status === 401 || result.response.status === 403 ? clear(out) : out; }
            return setTokens(NextResponse.json({ user: profile(result.data) }, { headers: { 'Cache-Control': 'no-store' } }), result.data);
        }
        if (request.method !== 'POST') return failure(405, 'Phương thức không được hỗ trợ.');
        if (action === 'login' || action === 'register') {
            let body: unknown; try { body = await request.json(); } catch { return failure(400, 'Dữ liệu JSON không hợp lệ.', 'INVALID_JSON'); }
            if (action === 'register' && body && typeof body === 'object' && !Array.isArray(body)) body = { fullName: '', ...body };
            const parsed = (action === 'login' ? loginSchema : registerFields).safeParse(body);
            if (!parsed.success) {
                const errors: Record<string, string> = {}; for (const issue of parsed.error.issues) { const name = String(issue.path[0]); errors[name] = errors[name] ? errors[name] + '; ' + issue.message : issue.message; }
                return NextResponse.json({ status: 400, code: 'VALIDATION_ERROR', message: 'Kiểm tra thông tin đã nhập.', errors }, { status: 400 });
            }
            const response = await call('/api/auth/' + action, { method: 'POST', headers: jsonHeaders, body: JSON.stringify(parsed.data) });
            if (!response.ok || action === 'register') return relay(response);
            const data = await response.json() as TokenResponse;
            return setTokens(NextResponse.json({ user: profile(data) }, { headers: { 'Cache-Control': 'no-store' } }), data);
        }
        if (action === 'logout') {
            let access = request.cookies.get(ACCESS)?.value; const refresh = request.cookies.get(REFRESH)?.value;
            if (!access && refresh) { const result = await rotate(refresh); if (!result.data) return clear(await relay(result.response.clone())); access = result.data.accessToken; }
            if (!access) return clear(NextResponse.json({ message: 'Đã đăng xuất.' }));
            let response = await call('/api/auth/logout', { method: 'POST', headers: { Authorization: `Bearer ${access}` } });
            if (response.status === 401 && refresh) { const result = await rotate(refresh); if (result.data) response = await call('/api/auth/logout', { method: 'POST', headers: { Authorization: `Bearer ${result.data.accessToken}` } }); }
            if (refresh) flights.delete(keyOf(refresh));
            return clear(await relay(response));
        }
        return failure(404, 'Không tìm thấy chức năng.');
    } catch { const out = failure(503, 'Không kết nối được dịch vụ xác thực. Vui lòng thử lại.', 'AUTHENTICATION_UNAVAILABLE'); return action === 'logout' ? clear(out) : out; }
}
export async function resourceRoute(request: NextRequest) {
    try {
        if (!['GET', 'HEAD'].includes(request.method) && !originAllowed(request)) return failure(403, 'Nguồn yêu cầu không hợp lệ.', 'CSRF_REJECTED');
        const path = request.nextUrl.pathname;
        if (path.split('/').some(segment => { try { const decoded = decodeURIComponent(segment); return decoded === '.' || decoded === '..' || /[\\/]/.test(decoded); } catch { return true; } })) return failure(400, 'Đường dẫn không hợp lệ.');
        const ownerEndpoint = request.method === 'GET' && path === '/api/owner/categories';
        const cartEndpoint = request.method === 'POST' && /^\/api\/cart\/(sync|clear)$/.test(path);
        if (!ownerEndpoint && !cartEndpoint && !/^\/api\/(products|customers|orders|admin|reports|categories|vouchers)(\/|$)/.test(path)) return failure(404, 'Không tìm thấy tài nguyên.');
        const isPublicEndpoint = request.method === 'GET' && (
            /^\/api\/categories(\/|$)/.test(path) ||
            (/^\/api\/products(\/|$)/.test(path) && path !== '/api/products/managed')
        );
        let access = request.cookies.get(ACCESS)?.value; const refresh = request.cookies.get(REFRESH)?.value;
        let rotated: TokenResponse | undefined;
        if (!access && refresh) {
            const result = await rotate(refresh);
            if (result.data) {
                rotated = result.data;
                access = rotated.accessToken;
            } else if (!isPublicEndpoint) {
                const out = await relay(result.response.clone());
                return result.response.status === 401 ? clear(out) : out;
            }
        }
        if (!access && !isPublicEndpoint) return clear(failure(401, 'Vui lòng đăng nhập.', 'SESSION_EXPIRED'));
        const body = ['GET', 'HEAD'].includes(request.method) ? undefined : await request.arrayBuffer();
        const headers = new Headers();
        for (const name of ['content-type', 'accept', 'idempotency-key']) { const value = request.headers.get(name); if (value) headers.set(name, value); }
        const send = () => {
            if (access) headers.set('Authorization', `Bearer ${access}`);
            return call(path + request.nextUrl.search, { method: request.method, headers, body });
        };
        let response = await send();
        if (response.status === 401 && refresh && !rotated && access) {
            const reason = await response.clone().json().catch(() => ({}));
            if (reason.code !== 'ACCOUNT_DISABLED') { const result = await rotate(refresh); if (!result.data) { const out = await relay(result.response.clone()); return result.response.status === 401 ? clear(out) : out; } rotated = result.data; access = rotated.accessToken; response = await send(); }
        }
        const out = await relay(response);
        if (response.status === 401 && !isPublicEndpoint) return clear(out);
        return rotated ? setTokens(out, rotated) : out;
    } catch { return failure(503, 'Không kết nối được máy chủ. Vui lòng thử lại.'); }
}

