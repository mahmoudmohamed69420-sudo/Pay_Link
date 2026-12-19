export type UserRole = 'CUSTOMER' | 'AGENT' | 'SUPPORT' | 'ADMIN';
export type VerificationLevel = 'BASIC' | 'VERIFIED';
export type AccountStatus = 'ACTIVE' | 'BLOCKED';
export type IntegrationType = 'REST_JSON' | 'SOAP_XML' | 'REST_ASYNC' | 'BATCH_CSV';
export type ServiceCategory = 'ELECTRICITY' | 'WATER' | 'MOBILE_TOPUP' | 'INTERNET';

export interface InputFieldDto {
  fieldName: string;
  dataType: string;
  required: boolean;
}

export interface SessionAccount {
  userId: string;
  role: UserRole;
  label: string;
  phoneNumber?: string;
}

export interface HealthResponse {
  status: string;
}

export interface RegisterRequest {
  phoneNumber: string;
  email?: string;
  password: string;
}

export interface UserResponse {
  userId: string;
  phoneNumber: string;
  role: UserRole;
  [key: string]: unknown;
}

export interface LimitResponse {
  verificationLevel: VerificationLevel;
  singlePaymentLimit: number;
  dailyPaymentLimit: number;
  updatedAt: string;
}

export interface UpdateLimitRequest {
  singlePaymentLimit: number;
  dailyPaymentLimit: number;
  reason: string;
}

export interface AccountSnapshot {
  userId: string;
  role: UserRole;
  accountStatus: AccountStatus;
  blockedUntil: string | null;
  singlePaymentLimit: number;
  [key: string]: unknown;
}
