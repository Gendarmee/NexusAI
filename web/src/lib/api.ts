import { clearSession, getToken } from './keycloak';
import type {
  ApiKey,
  BillingOverview,
  CheckoutResponse,
  Conversation,
  ConversationDetail,
  CreatedApiKey,
  DailyUsage,
  ModelInfo,
  PageResponse,
  Payment,
  PaymentProviders,
  Plan,
  Profile,
  Subscription,
  Transaction,
  UsageRecord
} from './types';

const API_BASE = import.meta.env.VITE_API_URL || '';

export class ApiRequestError extends Error {
  status: number;
  code?: string;
  details?: Record<string, unknown>;

  constructor(message: string, status: number, code?: string, details?: Record<string, unknown>) {
    super(message);
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

async function authHeaders(): Promise<HeadersInit> {
  const token = await getToken();
  return {
    Authorization: `Bearer ${token}`,
    'Content-Type': 'application/json'
  };
}

async function publicRequest<T>(path: string): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, {
    headers: { Accept: 'application/json' }
  });
  const text = await response.text();
  const body = text ? safeJson(text) : null;
  if (!response.ok) {
    throw new ApiRequestError(
      body?.error?.message ?? body?.message ?? `Ошибка запроса (${response.status})`,
      response.status,
      body?.error?.code ?? body?.code,
      body?.details
    );
  }
  return body as T;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = await authHeaders();
  const response = await fetch(`${API_BASE}${path}`, {
    ...init,
    headers: { ...headers, ...(init.headers ?? {}) }
  });

  if (response.status === 401) {
    clearSession();
    throw new ApiRequestError('Сессия истекла. Войдите снова.', 401);
  }

  const text = await response.text();
  const body = text ? safeJson(text) : null;
  if (!response.ok) {
    const message =
      body?.error?.message ?? body?.message ?? `Ошибка запроса (${response.status})`;
    throw new ApiRequestError(message, response.status, body?.error?.code ?? body?.code, body?.details);
  }
  return body as T;
}

function safeJson(text: string): any {
  try {
    return JSON.parse(text);
  } catch {
    return { message: text };
  }
}

export const api = {
  getProfile: () => request<Profile>('/api/v1/users/me'),
  updateProfile: (body: Partial<Profile>) =>
    request<Profile>('/api/v1/users/me', { method: 'PUT', body: JSON.stringify(body) }),

  listApiKeys: () => request<ApiKey[]>('/api/v1/users/me/api-keys'),
  createApiKey: (name: string) =>
    request<CreatedApiKey>('/api/v1/users/me/api-keys', {
      method: 'POST',
      body: JSON.stringify({ name })
    }),
  revokeApiKey: (id: string) =>
    request<void>(`/api/v1/users/me/api-keys/${id}`, { method: 'DELETE' }),

  listPlans: () => publicRequest<Plan[]>('/api/v1/plans'),
  billingOverview: () => request<BillingOverview>('/api/v1/billing/me'),
  transactions: (page = 0, size = 20) =>
    request<PageResponse<Transaction>>(`/api/v1/billing/transactions?page=${page}&size=${size}`),
  usage: (page = 0, size = 20) =>
    request<PageResponse<UsageRecord>>(`/api/v1/billing/usage?page=${page}&size=${size}`),
  dailyUsage: (days = 30) => {
    const to = new Date();
    const from = new Date(to.getTime() - days * 86_400_000);
    return request<DailyUsage[]>(
      `/api/v1/billing/usage/daily?from=${from.toISOString()}&to=${to.toISOString()}`
    );
  },
  cancelSubscription: () =>
    request<Subscription>('/api/v1/billing/subscription/cancel', { method: 'POST' }),
  resumeSubscription: () =>
    request<Subscription>('/api/v1/billing/subscription/resume', { method: 'POST' }),

  listModels: () => request<ModelInfo[]>('/api/v1/models'),
  listConversations: () => request<Conversation[]>('/api/v1/conversations'),
  createConversation: (body: { title?: string; model?: string }) =>
    request<Conversation>('/api/v1/conversations', {
      method: 'POST',
      body: JSON.stringify(body)
    }),
  getConversation: (id: string) => request<ConversationDetail>(`/api/v1/conversations/${id}`),
  deleteConversation: (id: string) =>
    request<void>(`/api/v1/conversations/${id}`, { method: 'DELETE' }),

  paymentProviders: () => request<PaymentProviders>('/api/v1/payments/providers'),
  createCheckout: (planCode: string, provider: 'MOCK' | 'STRIPE' = 'MOCK', renewal = false) =>
    request<CheckoutResponse>('/api/v1/payments/checkout', {
      method: 'POST',
      body: JSON.stringify({ planCode, provider, renewal })
    }),
  completeMockPayment: (id: string) =>
    request<Payment>(`/api/v1/payments/mock/${id}/complete`, { method: 'POST' }),
  payments: (page = 0, size = 20) =>
    request<PageResponse<Payment>>(`/api/v1/payments/me?page=${page}&size=${size}`),

  adminModels: () => request<ModelInfo[]>('/api/v1/admin/models'),
  syncModels: () => request<{ imported: number; total: number }>('/api/v1/admin/models/sync', { method: 'POST' }),
  adminPlans: () => request<Plan[]>('/api/v1/admin/plans'),
  createPlan: (body: Partial<Plan>) =>
    request<Plan>('/api/v1/admin/plans', { method: 'POST', body: JSON.stringify(body) }),
  updatePlan: (code: string, body: Partial<Plan>) =>
    request<Plan>(`/api/v1/admin/plans/${code}`, { method: 'PUT', body: JSON.stringify(body) }),
  adminUsers: (query = '', page = 0, size = 20) =>
    request<PageResponse<Profile>>(
      `/api/v1/admin/users?query=${encodeURIComponent(query)}&page=${page}&size=${size}`
    ),
  updateUserRoles: (id: string, roles: string[]) =>
    request<Profile>(`/api/v1/admin/users/${id}/roles`, {
      method: 'PATCH',
      body: JSON.stringify({ roles })
    }),
  adminPayments: (page = 0, size = 20) =>
    request<PageResponse<Payment>>(`/api/v1/admin/payments?page=${page}&size=${size}`),

  transcribe: async (audio: Blob, model = 'nexus/whisper', language = 'ru') => {
    const token = await getToken();
    const form = new FormData();
    form.append('file', audio, 'recording.webm');
    form.append('model', model);
    form.append('language', language);
    const response = await fetch(`${API_BASE}/v1/audio/transcriptions`, {
      method: 'POST',
      headers: { Authorization: `Bearer ${token}` },
      body: form
    });
    if (response.status === 401) {
      clearSession();
    }
    const body = await response.json();
    if (!response.ok) {
      throw new ApiRequestError(
        body?.error?.message ?? 'Не удалось распознать речь',
        response.status,
        body?.error?.code
      );
    }
    return body as { text: string; language?: string; duration?: number; model?: string };
  },

  speak: async (text: string, model = 'nexus/tts', voice = 'default') => {
    const token = await getToken();
    const response = await fetch(`${API_BASE}/v1/audio/speech`, {
      method: 'POST',
      headers: {
        Authorization: `Bearer ${token}`,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ model, input: text, voice, response_format: 'wav' })
    });
    if (response.status === 401) {
      clearSession();
    }
    if (!response.ok) {
      const body = await response.json().catch(() => null);
      throw new ApiRequestError(
        body?.error?.message ?? 'Не удалось синтезировать речь',
        response.status,
        body?.error?.code
      );
    }
    return response.blob();
  }
};

export interface StreamCallbacks {
  onDelta: (delta: string) => void;
  onUsage?: (usage: { promptTokens: number; completionTokens: number; chargedTokens?: number }) => void;
  signal?: AbortSignal;
}

export async function streamChat(
  body: Record<string, unknown>,
  callbacks: StreamCallbacks
): Promise<void> {
  const token = await getToken();
  const response = await fetch(`${API_BASE}/v1/chat/completions`, {
    method: 'POST',
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      Accept: 'text/event-stream'
    },
    body: JSON.stringify({ ...body, stream: true }),
    signal: callbacks.signal
  });

  if (!response.ok) {
    if (response.status === 401) {
      clearSession();
    }
    const text = await response.text();
    const parsed = safeJson(text);
    throw new ApiRequestError(
      parsed?.error?.message ?? parsed?.message ?? `Ошибка чата (${response.status})`,
      response.status,
      parsed?.error?.code ?? parsed?.code,
      parsed?.error?.details ?? parsed?.details
    );
  }
  if (!response.body) {
    throw new ApiRequestError('Пустой поток ответа', 500);
  }

  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  let buffer = '';

  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const events = buffer.split('\n\n');
    buffer = events.pop() ?? '';

    for (const event of events) {
      for (const line of event.split('\n')) {
        if (!line.startsWith('data:')) continue;
        const data = line.slice(5).trim();
        if (!data) continue;
        if (data === '[DONE]') return;
        const payload = safeJson(data);
        if (payload?.error) {
          throw new ApiRequestError(
            payload.error.message ?? 'Ошибка провайдера',
            502,
            payload.error.code
          );
        }
        const delta = payload?.choices?.[0]?.delta?.content;
        if (typeof delta === 'string' && delta.length > 0) {
          callbacks.onDelta(delta);
        }
        if (payload?.usage && callbacks.onUsage) {
          callbacks.onUsage({
            promptTokens: payload.usage.prompt_tokens ?? 0,
            completionTokens: payload.usage.completion_tokens ?? 0,
            chargedTokens: payload.usage.charged_tokens
          });
        }
      }
    }
  }
}

export function errorMessage(error: unknown): string {
  if (error instanceof ApiRequestError) return error.message;
  if (error instanceof Error) return error.message;
  return 'Неизвестная ошибка';
}
