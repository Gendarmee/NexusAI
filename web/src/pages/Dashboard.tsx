import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  ArrowUpRight,
  Bot,
  CalendarClock,
  Coins,
  CreditCard,
  Gauge,
  Sparkles,
  Zap
} from 'lucide-react';
import {
  Area,
  AreaChart,
  CartesianGrid,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis
} from 'recharts';
import { api, errorMessage } from '../lib/api';
import { daysLeft, formatDate, formatDateTime, formatNumber, formatTokens } from '../lib/format';
import type { BillingOverview, DailyUsage, Payment, UsageRecord } from '../lib/types';
import { useToast } from '../components/Toast';

export default function Dashboard() {
  const [overview, setOverview] = useState<BillingOverview | null>(null);
  const [daily, setDaily] = useState<DailyUsage[]>([]);
  const [usage, setUsage] = useState<UsageRecord[]>([]);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [loading, setLoading] = useState(true);
  const toast = useToast();

  useEffect(() => {
    let active = true;
    setLoading(true);
    Promise.all([
      api.billingOverview(),
      api.dailyUsage(30),
      api.usage(0, 8),
      api.payments(0, 4)
    ])
      .then(([overviewData, dailyData, usagePage, paymentPage]) => {
        if (!active) return;
        setOverview(overviewData);
        setDaily(dailyData);
        setUsage(usagePage.content);
        setPayments(paymentPage.content);
      })
      .catch((error) => toast.push(errorMessage(error), 'error'))
      .finally(() => active && setLoading(false));
    return () => {
      active = false;
    };
  }, [toast]);

  const chartData = daily.map((item) => ({
    date: new Date(item.date).toLocaleDateString('ru-RU', { day: '2-digit', month: '2-digit' }),
    tokens: item.chargedTokens,
    requests: item.requests
  }));

  if (loading) {
    return <div className="page-loading"><span className="spinner" /> Загружаем обзор…</div>;
  }

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <span className="eyebrow">Обзор</span>
          <h1>Ваш AI-пульт</h1>
          <p className="muted">Баланс, расход токенов и последние запросы в одном месте.</p>
        </div>
        <Link to="/chat" className="button button-primary">
          <Bot size={16} /> Новый чат
        </Link>
      </div>

      <div className="stats-grid">
        <StatCard
          icon={Coins}
          label="Доступно токенов"
          value={formatTokens(overview?.balance.available)}
          hint={`${formatNumber(overview?.balance.balance)} всего · ${formatNumber(overview?.balance.reserved)} в резерве`}
          accent="violet"
        />
        <StatCard
          icon={CalendarClock}
          label="Тариф"
          value={overview?.plan.name ?? 'Free'}
          hint={`${overview?.subscription.status ?? '—'} · осталось ${daysLeft(overview?.subscription.currentPeriodEnd)} дн.`}
          accent="cyan"
        />
        <StatCard
          icon={Activity}
          label="Запросов за 30 дней"
          value={formatNumber(overview?.usage.requests)}
          hint={`${formatTokens(overview?.usage.chargedTokens)} токенов списано`}
          accent="emerald"
        />
        <StatCard
          icon={Gauge}
          label="Средний расход"
          value={formatTokens(
            (overview?.usage.chargedTokens ?? 0) / Math.max(1, overview?.usage.requests ?? 1)
          )}
          hint="токенов на запрос"
          accent="amber"
        />
      </div>

      <div className="dashboard-grid">
        <section className="panel panel-wide">
          <div className="panel-header">
            <div>
              <h2>Расход токенов</h2>
              <p className="muted">Списано за последние 30 дней</p>
            </div>
            <span className="pill">{formatTokens(overview?.usage.chargedTokens)} за период</span>
          </div>
          <div className="chart-wrap">
            {chartData.length === 0 ? (
              <div className="empty-state">
                <Sparkles size={24} />
                <p>Пока нет данных. Отправьте первый запрос в чате.</p>
              </div>
            ) : (
              <ResponsiveContainer width="100%" height={280}>
                <AreaChart data={chartData} margin={{ top: 10, right: 10, left: -18, bottom: 0 }}>
                  <defs>
                    <linearGradient id="tokens" x1="0" y1="0" x2="0" y2="1">
                      <stop offset="5%" stopColor="#8b5cf6" stopOpacity={0.55} />
                      <stop offset="95%" stopColor="#8b5cf6" stopOpacity={0} />
                    </linearGradient>
                  </defs>
                  <CartesianGrid strokeDasharray="3 3" stroke="rgba(148,163,184,0.12)" />
                  <XAxis dataKey="date" stroke="#64748b" tickLine={false} axisLine={false} fontSize={12} />
                  <YAxis stroke="#64748b" tickLine={false} axisLine={false} fontSize={12} />
                  <Tooltip
                    contentStyle={{
                      background: '#10162b',
                      border: '1px solid rgba(148,163,184,0.2)',
                      borderRadius: 12,
                      color: '#e2e8f0'
                    }}
                  />
                  <Area type="monotone" dataKey="tokens" stroke="#a78bfa" strokeWidth={2} fill="url(#tokens)" />
                </AreaChart>
              </ResponsiveContainer>
            )}
          </div>
        </section>

        <section className="panel">
          <div className="panel-header">
            <div>
              <h2>Быстрые действия</h2>
              <p className="muted">Всё для запуска</p>
            </div>
          </div>
          <div className="quick-actions">
            <Link to="/chat" className="quick-action">
              <span className="quick-icon"><Bot size={18} /></span>
              <span><strong>Открыть чат</strong><small>Стриминг и голос</small></span>
              <ArrowUpRight size={16} />
            </Link>
            <Link to="/keys" className="quick-action">
              <span className="quick-icon"><Zap size={18} /></span>
              <span><strong>Создать API-ключ</strong><small>Для SDK и curl</small></span>
              <ArrowUpRight size={16} />
            </Link>
            <Link to="/billing" className="quick-action">
              <span className="quick-icon"><CreditCard size={18} /></span>
              <span><strong>Пополнить баланс</strong><small>Тарифы и платежи</small></span>
              <ArrowUpRight size={16} />
            </Link>
          </div>
        </section>
      </div>

      <div className="dashboard-grid">
        <section className="panel panel-wide">
          <div className="panel-header">
            <div>
              <h2>Последние запросы</h2>
              <p className="muted">Метаданные без текстов промптов</p>
            </div>
            <Link to="/billing" className="text-link">Вся история <ArrowUpRight size={14} /></Link>
          </div>
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Время</th>
                  <th>Модель</th>
                  <th>Токены</th>
                  <th>Списано</th>
                  <th>Статус</th>
                </tr>
              </thead>
              <tbody>
                {usage.length === 0 && (
                  <tr><td colSpan={5} className="muted center">Запросов пока нет</td></tr>
                )}
                {usage.map((record) => (
                  <tr key={record.requestId}>
                    <td>{formatDateTime(record.createdAt)}</td>
                    <td><code>{record.model}</code></td>
                    <td>{formatNumber(record.totalTokens)}</td>
                    <td>{formatNumber(record.chargedTokens)}</td>
                    <td><StatusBadge status={record.status} /></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        <section className="panel">
          <div className="panel-header">
            <div>
              <h2>Платежи</h2>
              <p className="muted">Последние транзакции</p>
            </div>
          </div>
          <div className="payment-list">
            {payments.length === 0 && <p className="muted">Платежей пока нет.</p>}
            {payments.map((payment) => (
              <div className="payment-row" key={payment.id}>
                <div>
                  <strong>{payment.planCode}</strong>
                  <small>{formatDate(payment.createdAt)} · {payment.provider}</small>
                </div>
                <div className="payment-amount">
                  <span>{(payment.amountCents / 100).toFixed(2)} {payment.currency}</span>
                  <StatusBadge status={payment.status} />
                </div>
              </div>
            ))}
          </div>
        </section>
      </div>
    </div>
  );
}

function StatCard({
  icon: Icon,
  label,
  value,
  hint,
  accent
}: {
  icon: typeof Coins;
  label: string;
  value: string;
  hint: string;
  accent: string;
}) {
  return (
    <div className={`stat-card stat-${accent}`}>
      <div className="stat-icon"><Icon size={20} /></div>
      <div className="stat-label">{label}</div>
      <div className="stat-value">{value}</div>
      <div className="stat-hint">{hint}</div>
    </div>
  );
}

function StatusBadge({ status }: { status: string }) {
  const normalized = status.toLowerCase();
  const tone =
    normalized.includes('success') || normalized.includes('complete') || normalized.includes('active')
      ? 'success'
      : normalized.includes('fail') || normalized.includes('expired')
        ? 'danger'
        : 'neutral';
  return <span className={`badge badge-${tone}`}>{status}</span>;
}
