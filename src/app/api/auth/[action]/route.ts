import { NextRequest } from 'next/server';
import { authRoute } from '@/features/auth/server';
type Context = { params: Promise<{ action: string }> };
export async function GET(request: NextRequest, context: Context) { return authRoute(request, (await context.params).action); }
export async function POST(request: NextRequest, context: Context) { return authRoute(request, (await context.params).action); }
