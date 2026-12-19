import type { SessionAccount } from './types';

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly payload: unknown;

  constructor(status: number, code: string, message: string, payload: unknown) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
    this.payload = payload;
  }
}

export interface ApiRequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  account?: SessionAccount | null;
  body?: unknown;
  idempotencyKey?: string;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function readStringField(obj: Record<string, unknown>, key: string): string | null {
  const val = obj[key];
  return typeof val === 'string' && val.trim().length > 0 ? val : null;
}

export async function apiFetch<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  const { method = 'GET', account, body, idempotencyKey } = options;
  const headers = new Headers();

  if (account) {
    headers.set('X-User-Id', account.userId);
    headers.set('X-User-Role', account.role);
  }
  if (idempotencyKey) {
    headers.set('Idempotency-Key', idempotencyKey);
  }
  if (body !== undefined) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(path, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  });

  const text = await response.text();
  let parsed: unknown = undefined;
  if (text.length > 0) {
    try {
      parsed = JSON.parse(text);
    } catch {
      parsed = text;
    }
  }

  if (!response.ok) {
    let code = `HTTP_${response.status}`;
    let message = response.statusText || `Request failed (${response.status})`;
    if (isRecord(parsed)) {
      code = readStringField(parsed, 'code') ?? code;
      message =
        readStringField(parsed, 'message') ??
        readStringField(parsed, 'error') ??
        readStringField(parsed, 'detail') ??
        message;
    } else if (typeof parsed === 'string' && parsed.trim().length > 0) {
      message = parsed;
    }
    throw new ApiError(response.status, code, message, parsed);
  }

  return parsed as T;
}
