export type EmailStatus = 'FAILED' | 'PENDING' | 'PROCESSING' | 'SENT' | 'CANCELLED';

export interface AdminEmail {
  id: number;
  eventKey: string;
  recipient: string;
  subject: string;
  status: EmailStatus | string;
  attempts: number;
  nextAttemptAt: string | null;
  sentAt: string | null;
  lastError: string | null;
  createdAt: string;
}

export interface AdminEmailListParams {
  status?: string;
  page?: number;
  size?: number;
  limit?: number;
  offset?: number;
}

export type EmailStatsMap = Record<string, number>;

export interface UpdateRecipientPayload {
  recipient: string;
}
