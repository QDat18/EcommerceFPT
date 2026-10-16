export class ApiError extends Error {
  constructor(message: string, readonly status: number, readonly code?: string,
    readonly fields: Record<string, string> = {}, readonly traceId?: string) {
    super(message); this.name = 'ApiError';
  }
}
