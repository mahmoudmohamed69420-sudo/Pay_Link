import { apiFetch } from './client';
import type {
  AccountSnapshot,
  HealthResponse,
  LimitResponse,
  RegisterRequest,
  SessionAccount,
  UpdateLimitRequest,
  UserResponse,
  VerificationLevel,
} from './types';

function cleanRegistration(req: RegisterRequest): RegisterRequest {
  const trimmedEmail = req.email?.trim();
  return {
    phoneNumber: req.phoneNumber.trim(),
    email: trimmedEmail ? trimmedEmail : undefined,
    password: req.password,
  };
}

export function getHealth(): Promise<HealthResponse> {
  return apiFetch<HealthResponse>('/api/v1/health');
}

export function registerCustomer(req: RegisterRequest): Promise<UserResponse> {
  return apiFetch<UserResponse>('/api/v1/customers', {
    method: 'POST',
    body: cleanRegistration(req),
  });
}

export function getCustomer(account: SessionAccount, id: string): Promise<UserResponse> {
  return apiFetch<UserResponse>(`/api/v1/customers/${encodeURIComponent(id.trim())}`, {
    account,
  });
}

export function registerAgent(account: SessionAccount, req: RegisterRequest): Promise<UserResponse> {
  return apiFetch<UserResponse>('/api/v1/admin/agents', {
    method: 'POST',
    account,
    body: cleanRegistration(req),
  });
}

export function listLimits(account: SessionAccount): Promise<LimitResponse[]> {
  return apiFetch<LimitResponse[]>('/api/v1/admin/limits', { account });
}

export function updateLimit(
  account: SessionAccount,
  level: VerificationLevel,
  req: UpdateLimitRequest,
): Promise<LimitResponse> {
  return apiFetch<LimitResponse>(`/api/v1/admin/limits/${level}`, {
    method: 'PUT',
    account,
    body: req,
  });
}

export function blockAccount(
  account: SessionAccount,
  id: string,
  reason: string,
  until?: string,
): Promise<AccountSnapshot> {
  const trimmedUntil = until?.trim();
  return apiFetch<AccountSnapshot>(`/api/v1/support/accounts/${encodeURIComponent(id.trim())}/block`, {
    method: 'POST',
    account,
    body: {
      reason: reason.trim(),
      until: trimmedUntil ? trimmedUntil : undefined,
    },
  });
}

export function unblockAccount(
  account: SessionAccount,
  id: string,
  reason: string,
): Promise<AccountSnapshot> {
  return apiFetch<AccountSnapshot>(`/api/v1/support/accounts/${encodeURIComponent(id.trim())}/unblock`, {
    method: 'POST',
    account,
    body: { reason: reason.trim() },
  });
}
