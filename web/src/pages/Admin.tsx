import { useEffect, useState } from 'react';
import {
  Check,
  Loader2,
  Plus,
  RefreshCw,
  Shield,
  ShieldCheck,
  Sparkles,
  Users,
  X
} from 'lucide-react';
import { useAuth } from '../AuthContext';
import { api, errorMessage } from '../lib/api';
import { formatDate, formatMoney, formatTokens } from '../lib/format';
import type { ModelInfo, PageResponse, Payment, Plan, Profile } from '../lib/types';
import { useToast } from '../components/Toast';

type Tab = 'models' | 'plans' | 'users' | 'payments';

export default function Admin() {
  const { isAdmin } = useAuth();
  const [tab, setTab] = useState<Tab>('models');
  const [models, setModels] = useState<ModelInfo[]>([]);
  const [plans, setPlans] = useState<Plan[]>([]);
  const [users, setUsers] = useState<PageResponse<Profile> | null>(null);
  const [payments, setPayments] = useState<PageResponse<Payment> | null>(null);
  const [loading, setLoading] = useState(false);
  const [syncing, setSyncing] = useState(false);
  const [query, setQuery] = useState('');
  const [showPlanForm, setShowPlanForm] = useState(false);
  const toast = useToast();

  async function load(current: Tab = tab) {
    setLoading(true);
    try {
      if (current === 'models') setModels(await api.adminModels());
      if (current === 'plans') setPlans(await api.adminPlans());
      if (current === 'users') setUsers(await api.adminUsers(query));
      if (current === 'payments') setPayments(await api.adminPayments());
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (isAdmin) load(tab);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [tab, isAdmin]);

  if (!isAdmin) {
    return (
      <div className="page">
        <div className="empty-state panel">
          <Shield size={28} />
          <h2>Нужны права администратора</h2>
          <p className="muted">Войдите как <code>admin</code> или выдайте роль ADMIN в Keycloak.</p>
        </div>
      </div>
    );
  }

  async function syncModels() {
    setSyncing(true);
    try {
      const result = await api.syncModels();
      toast.push(`Импортировано ${result.imported} моделей (всего ${result.total})`, 'success');
      await load('models');
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setSyncing(false);
    }
  }

  async function toggleAdmin(user: Profile) {
    const isUserAdmin = user.roles.map((role) => role.toUpperCase()).includes('ADMIN');
    const roles = isUserAdmin ? ['USER'] : ['USER', 'ADMIN'];
    try {
      await api.updateUserRoles(user.id, roles);
      toast.push('Роли обновлены', 'success');
      await load('users');
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    }
  }

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <span className="eyebrow">Администрирование</span>
          <h1>Управление платформой</h1>
          <p className="muted">Модели, тарифы, пользователи и платежи.</p>
        </div>
        <button className="button button-secondary" onClick={() => load()} disabled={loading}>
          {loading ? <Loader2 size={16} className="spin" /> : <RefreshCw size={16} />} Обновить
        </button>
      </div>

      <div className="docs-tabs">
        {(['models', 'plans', 'users', 'payments'] as Tab[]).map((item) => (
          <button key={item} className={`docs-tab ${tab === item ? 'active' : ''}`} onClick={() => setTab(item)}>
            {item === 'models' && <Sparkles size={15} />}
            {item === 'plans' && <ShieldCheck size={15} />}
            {item === 'users' && <Users size={15} />}
            {item === 'payments' && <Shield size={15} />}
            {labels[item]}
          </button>
        ))}
      </div>

      {tab === 'models' && (
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2>Каталог моделей</h2>
              <p className="muted">Маршрутизация на OpenRouter, OpenAI, Ollama или mock.</p>
            </div>
            <button className="button button-primary button-small" onClick={syncModels} disabled={syncing}>
              {syncing ? <Loader2 size={14} className="spin" /> : <RefreshCw size={14} />} Sync OpenRouter
            </button>
          </div>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>ID</th><th>Провайдер</th><th>Capabilities</th><th>Контекст</th><th>Множитель</th><th>Free</th><th>Вкл.</th></tr>
              </thead>
              <tbody>
                {models.map((model) => (
                  <tr key={model.id}>
                    <td><code>{model.id}</code><div className="muted small">{model.name}</div></td>
                    <td>{model.provider}</td>
                    <td>{model.capabilities.join(', ')}</td>
                    <td>{model.contextLength ? formatTokens(model.contextLength) : '—'}</td>
                    <td>{model.multiplier}×</td>
                    <td>{model.free ? <Check size={15} className="text-success" /> : '—'}</td>
                    <td>{model.enabled ? 'да' : 'нет'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {tab === 'plans' && (
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2>Тарифы</h2>
              <p className="muted">Цены в минорных единицах (центы).</p>
            </div>
            <button className="button button-primary button-small" onClick={() => setShowPlanForm(true)}>
              <Plus size={14} /> Новый тариф
            </button>
          </div>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Код</th><th>Название</th><th>Цена</th><th>Токены</th><th>Дней</th><th>Активен</th></tr>
              </thead>
              <tbody>
                {plans.map((plan) => (
                  <tr key={plan.code}>
                    <td><code>{plan.code}</code></td>
                    <td>{plan.name}</td>
                    <td>{formatMoney(plan.priceCents, plan.currency)}</td>
                    <td>{formatTokens(plan.tokens)}</td>
                    <td>{plan.durationDays}</td>
                    <td>{plan.active ? 'да' : 'нет'}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {tab === 'users' && (
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2>Пользователи</h2>
              <p className="muted">Роли синхронизируются с локальным профилем.</p>
            </div>
            <div className="inline-search">
              <input
                value={query}
                onChange={(event) => setQuery(event.target.value)}
                onKeyDown={(event) => event.key === 'Enter' && load('users')}
                placeholder="Поиск по email или имени"
              />
              <button className="button button-secondary button-small" onClick={() => load('users')}>Найти</button>
            </div>
          </div>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Пользователь</th><th>Email</th><th>Роли</th><th>Создан</th><th /></tr>
              </thead>
              <tbody>
                {users?.content.map((user) => (
                  <tr key={user.id}>
                    <td><strong>{user.displayName}</strong><div className="muted small">{user.id}</div></td>
                    <td>{user.email}</td>
                    <td>{user.roles.map((role) => <span key={role} className="badge badge-neutral">{role}</span>)}</td>
                    <td>{formatDate(user.createdAt)}</td>
                    <td className="right">
                      <button className="button button-ghost button-small" onClick={() => toggleAdmin(user)}>
                        <Shield size={14} /> {user.roles.map((r) => r.toUpperCase()).includes('ADMIN') ? 'Снять admin' : 'Сделать admin'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {tab === 'payments' && (
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2>Платежи</h2>
              <p className="muted">Все провайдеры и статусы.</p>
            </div>
          </div>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr><th>Дата</th><th>Пользователь</th><th>Тариф</th><th>Провайдер</th><th>Сумма</th><th>Статус</th></tr>
              </thead>
              <tbody>
                {payments?.content.map((payment) => (
                  <tr key={payment.id}>
                    <td>{formatDate(payment.createdAt)}</td>
                    <td><code>{payment.id.slice(0, 8)}</code></td>
                    <td>{payment.planCode}</td>
                    <td>{payment.provider}</td>
                    <td>{formatMoney(payment.amountCents, payment.currency)}</td>
                    <td><span className="badge badge-neutral">{payment.status}</span></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {showPlanForm && (
        <PlanForm
          onClose={() => setShowPlanForm(false)}
          onSaved={async () => {
            setShowPlanForm(false);
            await load('plans');
          }}
        />
      )}
    </div>
  );
}

function PlanForm({ onClose, onSaved }: { onClose: () => void; onSaved: () => Promise<void> }) {
  const [form, setForm] = useState({
    code: '',
    name: '',
    description: '',
    priceCents: 0,
    currency: 'USD',
    tokens: 1_000_000,
    durationDays: 30,
    features: ''
  });
  const [saving, setSaving] = useState(false);
  const toast = useToast();

  async function save() {
    setSaving(true);
    try {
      await api.createPlan({
        ...form,
        code: form.code.toUpperCase(),
        features: form.features.split('\n').map((item) => item.trim()).filter(Boolean),
        active: true,
        sortOrder: 0
      });
      toast.push('Тариф создан', 'success');
      await onSaved();
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal modal-wide" onClick={(event) => event.stopPropagation()}>
        <div className="modal-header">
          <h2>Новый тариф</h2>
          <button className="icon-button" onClick={onClose}><X size={18} /></button>
        </div>
        <div className="form-grid">
          <label className="field"><span>Код</span><input value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} placeholder="STARTER" /></label>
          <label className="field"><span>Название</span><input value={form.name} onChange={(e) => setForm({ ...form, name: e.target.value })} /></label>
          <label className="field"><span>Цена (центы)</span><input type="number" value={form.priceCents} onChange={(e) => setForm({ ...form, priceCents: Number(e.target.value) })} /></label>
          <label className="field"><span>Токены</span><input type="number" value={form.tokens} onChange={(e) => setForm({ ...form, tokens: Number(e.target.value) })} /></label>
          <label className="field"><span>Дней</span><input type="number" value={form.durationDays} onChange={(e) => setForm({ ...form, durationDays: Number(e.target.value) })} /></label>
          <label className="field"><span>Валюта</span><input value={form.currency} onChange={(e) => setForm({ ...form, currency: e.target.value.toUpperCase() })} /></label>
          <label className="field field-wide"><span>Описание</span><input value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} /></label>
          <label className="field field-wide"><span>Фичи (по одной на строку)</span><textarea rows={4} value={form.features} onChange={(e) => setForm({ ...form, features: e.target.value })} /></label>
        </div>
        <div className="modal-actions">
          <button className="button button-secondary" onClick={onClose}>Отмена</button>
          <button className="button button-primary" onClick={save} disabled={saving || !form.code || !form.name}>
            {saving ? <Loader2 size={16} className="spin" /> : <Plus size={16} />} Создать
          </button>
        </div>
      </div>
    </div>
  );
}

const labels: Record<Tab, string> = {
  models: 'Модели',
  plans: 'Тарифы',
  users: 'Пользователи',
  payments: 'Платежи'
};
