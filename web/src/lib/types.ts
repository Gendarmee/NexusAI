export type Role = 'USER' | 'ADMIN';

export interface Profile {
  id: string;
  email: string;
  displayName: string;
  avatarUrl?: string | null;
  locale: string;
  timezone: string;
  roles: string[];
  active: boolean;
  createdAt: string;
  lastSeenAt?: string | null;
}

export interface Plan {
  code: string;
  name: string;
  description?: string;
  priceCents: number;
  currency: string;
  tokens: number;
  durationDays: number;
  features: string[];
  active: boolean;
  sortOrder: number;
}

export interface Balance {
  userId: string;
  balance: number;
  reserved: number;
  available: number;
  lifetimeGranted: number;
  lifetimeSpent: number;
}

export interface Subscription {
  planCode: string;
  status: string;
  currentPeriodStart: string;
  currentPeriodEnd: string;
  cancelAtPeriodEnd: boolean;
  provider?: string | null;
  autoRenew: boolean;
}

export interface UsageSummary {
  requests: number;
  promptTokens: number;
  completionTokens: number;
  chargedTokens: number;
  from: string;
  to: string;
}

export interface BillingOverview {
  balance: Balance;
  subscription: Subscription;
  plan: Plan;
  usage: UsageSummary;
}

export interface PaymentProviders {
  stripeEnabled: boolean;
  mockEnabled: boolean;
}

export interface Transaction {
  id: string;
  type: string;
  amount: number;
  balanceAfter: number;
  reason: string;
  referenceId: string;
  createdAt: string;
}

export interface UsageRecord {
  requestId: string;
  model: string;
  promptTokens: number;
  completionTokens: number;
  totalTokens: number;
  chargedTokens: number;
  latencyMs?: number | null;
  status: string;
  createdAt: string;
}

export interface DailyUsage {
  date: string;
  requests: number;
  promptTokens: number;
  completionTokens: number;
  chargedTokens: number;
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface ModelInfo {
  id: string;
  name: string;
  description?: string;
  provider: string;
  capabilities: string[];
  contextLength: number;
  multiplier: number;
  free: boolean;
  enabled: boolean;
  inputPricePerMillion: number;
  outputPricePerMillion: number;
  sortOrder: number;
}

export interface Conversation {
  id: string;
  title: string;
  model: string;
  createdAt: string;
  updatedAt: string;
}

export interface Message {
  id: string;
  role: 'system' | 'user' | 'assistant' | 'tool';
  content: unknown;
  model?: string;
  promptTokens: number;
  completionTokens: number;
  status: string;
  createdAt: string;
}

export interface ConversationDetail {
  conversation: Conversation;
  messages: Message[];
}

export interface CheckoutResponse {
  paymentId: string;
  provider: string;
  status: string;
  checkoutUrl: string;
  amountCents: number;
  currency: string;
  planCode: string;
  planName: string;
}

export interface Payment {
  id: string;
  planCode: string;
  provider: string;
  status: string;
  amountCents: number;
  currency: string;
  checkoutUrl?: string;
  createdAt: string;
  completedAt?: string | null;
}

export interface ApiKey {
  id: string;
  name: string;
  prefix: string;
  last4: string;
  createdAt: string;
  lastUsedAt?: string | null;
  revokedAt?: string | null;
  expiresAt?: string | null;
}

export interface CreatedApiKey extends ApiKey {
  key: string;
}

export interface ChatMessage {
  role: 'system' | 'user' | 'assistant' | 'tool';
  content: string;
}

export interface StreamUsage {
  promptTokens: number;
  completionTokens: number;
  chargedTokens?: number;
}

export interface ApiErrorShape {
  error?: { message?: string; code?: string; type?: string };
  code?: string;
  message?: string;
  details?: Record<string, unknown>;
}
