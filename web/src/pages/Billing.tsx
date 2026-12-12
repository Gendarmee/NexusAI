import { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowUpRight, Check, CreditCard, Loader2, RefreshCw, ShieldCheck, Sparkles } from 'lucide-react';
import { api, errorMessage } from '../lib/api';
import { daysLeft, formatDate, formatMoney, formatTokens } from '../lib/format';
import type { BillingOverview, Payment, PaymentProviders, Plan } from '../lib/types';
import { useToast } from '../components/Toast';

export default function Billing() {
  const [plans, setPlans] = useState<Plan[]>([]);
  const [overview, setOverview] = useState<BillingOverview | null>(null);
  const [payments, setPayments] = useState<Payment[]>([]);
  const [providers, setProviders] = useState<PaymentProviders | null>(null);
  const [provider, setProvider] = useState<'MOCK' | 'STRIPE'>('MOCK');
  const [busyPlan, setBusyPlan] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const toast = useToast();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();

  async function load() {
    setLoading(true);
    try {
      const [planList, billing, paymentPage, paymentProviders] = await Promise.all([
        api.listPlans(),
        api.billingOverview(),
        api.payments(0, 10),
        api.paymentProviders()
      ]);
      setPlans(planList);
      setOverview(billing);
      setPayments(paymentPage.content);
      setProviders(paymentProviders);
      if (!paymentProviders.stripeEnabled) {
        setProvider('MOCK');
      }
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
    if (searchParams.get('status') === 'success') {
      toast.push('Оплата прошла успешно. Баланс обновлён.', 'success');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function choosePlan(plan: Plan) {
    if (provider === 'STRIPE' && providers && !providers.stripeEnabled) {
      setProvider('MOCK');
      toast.push('Stripe не настроен. Используйте Mock или добавьте тестовые ключи в .env.', 'error');
      return;
    }
    if (overview && plan.code === overview.plan.code) {
      if (overview.subscription.cancelAtPeriodEnd) {
        await resumeSubscription();
      } else {
        toast.push('Этот тариф уже активен', 'info');
      }
      return;
    }
    if (overview && overview.plan.priceCents > 0 && overview.subscription.status === 'ACTIVE') {
      const confirmed = window.confirm(
        `Смена тарифа на «${plan.name}» начнёт новый период. Остаток текущего периода не переносится. Продолжить?`
      );
      if (!confirmed) return;
    }
    setBusyPlan(plan.code);
    try {
      const checkout = await api.createCheckout(plan.code, provider);
      if (checkout.checkoutUrl?.includes('/checkout/mock/')) {
        navigate(`/checkout/mock/${checkout.paymentId}`);
      } else if (checkout.checkoutUrl) {
        window.location.href = checkout.checkoutUrl;
      } else {
        toast.push('Платёжная ссылка не получена', 'error');
      }
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setBusyPlan(null);
    }
  }

  async function cancelSubscription() {
    try {
      await api.cancelSubscription();
      toast.push('Автопродление отключено. Тариф будет доступен до конца периода.', 'success');
      await load();
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    }
  }

  async function resumeSubscription() {
    setBusyPlan('resume');
    try {
      await api.resumeSubscription();
      toast.push('Автопродление включено', 'success');
      await load();
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setBusyPlan(null);
    }
  }

  async function renewCurrentPeriod() {
    if (!overview) return;
    if (provider === 'STRIPE' && providers && !providers.stripeEnabled) {
      setProvider('MOCK');
      toast.push('Stripe не настроен. Используйте Mock или добавьте тестовые ключи в .env.', 'error');
      return;
    }
    setBusyPlan('renew');
    try {
      const checkout = await api.createCheckout(overview.plan.code, provider, true);
      if (checkout.checkoutUrl?.includes('/checkout/mock/')) {
        navigate(`/checkout/mock/${checkout.paymentId}`);
      } else if (checkout.checkoutUrl) {
        window.location.href = checkout.checkoutUrl;
      } else {
        toast.push('Платёжная ссылка не получена', 'error');
      }
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setBusyPlan(null);
    }
  }

  const usedPercent = overview
    ? Math.min(100, Math.round((overview.balance.available / Math.max(1, overview.plan.tokens)) * 100))
    : 0;
  const lowBalance = Boolean(
    overview && overview.plan.priceCents > 0 && overview.balance.available < overview.plan.tokens * 0.1
  );

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <span className="eyebrow">Биллинг</span>
          <h1>Тарифы и баланс</h1>
          <p className="muted">Один аккаунт — все модели. Токены списываются только за фактические запросы.</p>
        </div>
        <button className="button button-secondary" onClick={load} disabled={loading}>
          {loading ? <Loader2 size={16} className="spin" /> : <RefreshCw size={16} />} Обновить
        </button>
      </div>

      {overview && (
        <section className="panel balance-panel">
          <div className="balance-copy">
            <div className="balance-label"><CreditCard size={16} /> Текущий баланс</div>
            <div className="balance-value">{formatTokens(overview.balance.available)}</div>
            <div className="muted">
              {formatTokens(overview.balance.balance)} всего · {formatTokens(overview.balance.reserved)} зарезервировано
            </div>
            <div className="progress">
              <div className="progress-bar" style={{ width: `${Math.max(3, usedPercent)}%` }} />
            </div>
            <div className="balance-meta">
              <span>
                {overview.plan.name} · {overview.subscription.autoRenew ? 'автопродление' : 'без автопродления'}
              </span>
              <span>
                {overview.subscription.autoRenew
                  ? `следующее списание ${formatDate(overview.subscription.currentPeriodEnd)}`
                  : `доступ до ${formatDate(overview.subscription.currentPeriodEnd)}`}
                {' · '}
                осталось {daysLeft(overview.subscription.currentPeriodEnd)} дн.
              </span>
            </div>
          </div>
          <div className="balance-side">
            <div className="mini-stat">
              <span>Запросов</span>
              <strong>{overview.usage.requests.toLocaleString('ru-RU')}</strong>
            </div>
            <div className="mini-stat">
              <span>Списано</span>
              <strong>{formatTokens(overview.usage.chargedTokens)}</strong>
            </div>
            <div className="mini-stat">
              <span>Период до</span>
              <strong>{formatDate(overview.subscription.currentPeriodEnd)}</strong>
            </div>
            {overview.subscription.cancelAtPeriodEnd ? (
              <button
                className="button button-ghost button-small"
                onClick={resumeSubscription}
                disabled={busyPlan === 'resume'}
              >
                {busyPlan === 'resume' ? <Loader2 size={14} className="spin" /> : <RefreshCw size={14} />}
                Возобновить автопродление
              </button>
            ) : (
              <button className="button button-ghost button-small" onClick={cancelSubscription}>
                Отключить автопродление
              </button>
            )}
            {lowBalance && overview.subscription.status === 'ACTIVE' && !overview.subscription.cancelAtPeriodEnd && (
              <button
                className="button button-primary button-small"
                onClick={renewCurrentPeriod}
                disabled={busyPlan === 'renew'}
              >
                {busyPlan === 'renew' ? <Loader2 size={14} className="spin" /> : <RefreshCw size={14} />}
                Продлить сейчас
              </button>
            )}
            {lowBalance && (
              <span className="muted small">
                Осталось меньше 10% квоты. Продление спишет следующий период и пополнит квоту.
              </span>
            )}
          </div>
        </section>
      )}

      <div className="billing-toolbar">
        <div>
          <h2>Выберите тариф</h2>
          <p className="muted">
            Подписка продлевается автоматически. Смена тарифа начинает новый период,
            остаток текущего периода не переносится.
          </p>
        </div>
        <div className="segmented">
          <button className={provider === 'MOCK' ? 'active' : ''} onClick={() => setProvider('MOCK')}>
            Mock (локальный тест)
          </button>
          <button
            className={provider === 'STRIPE' ? 'active' : ''}
            onClick={() => setProvider('STRIPE')}
            disabled={!providers?.stripeEnabled}
            title={!providers?.stripeEnabled
              ? 'Добавьте STRIPE_SECRET_KEY и STRIPE_WEBHOOK_SECRET в .env'
              : 'Stripe test mode'}
          >
            Stripe{!providers?.stripeEnabled ? ' · не настроен' : ''}
          </button>
        </div>
      </div>

      <div className="pricing-grid">
        {plans.map((plan) => {
          const current = plan.code === overview?.plan.code;
          const canResume = current && overview?.subscription.cancelAtPeriodEnd;
          const activePaid = Boolean(
            overview && overview.plan.priceCents > 0 && overview.subscription.status === 'ACTIVE'
          );
          const label = current
            ? canResume ? 'Возобновить' : 'Активен'
            : activePaid ? 'Сменить тариф' : 'Выбрать и оплатить';
          return (
            <div className={`pricing-card ${current ? 'pricing-current' : ''}`} key={plan.code}>
              {current && <div className="pricing-badge">Текущий</div>}
              <h3>{plan.name}</h3>
              <div className="pricing-price">
                {plan.priceCents === 0 ? 'Бесплатно' : formatMoney(plan.priceCents, plan.currency)}
                {plan.priceCents > 0 && <span>/ {plan.durationDays} дней</span>}
              </div>
              <div className="pricing-tokens">{formatTokens(plan.tokens)} токенов в месяц</div>
              <ul className="check-list">
                {plan.features.map((feature) => (
                  <li key={feature}><Check size={15} /> {feature}</li>
                ))}
              </ul>
              <button
                className={`button ${current ? 'button-secondary' : 'button-primary'} button-block`}
                onClick={() => choosePlan(plan)}
                disabled={(current && !canResume) || busyPlan === plan.code || busyPlan === 'resume'}
              >
                {busyPlan === plan.code || (current && busyPlan === 'resume')
                  ? <Loader2 size={16} className="spin" />
                  : current
                    ? canResume ? <RefreshCw size={16} /> : <ShieldCheck size={16} />
                    : activePaid ? <ArrowUpRight size={16} /> : <Sparkles size={16} />}
                {label}
              </button>
            </div>
          );
        })}
      </div>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2>История платежей</h2>
            <p className="muted">Первичная оплата и смены тарифа. Продления выполняются автоматически.</p>
          </div>
        </div>
        <div className="table-wrap">
          <table className="table">
            <thead>
              <tr>
                <th>Дата</th>
                <th>Тариф</th>
                <th>Провайдер</th>
                <th>Сумма</th>
                <th>Статус</th>
              </tr>
            </thead>
            <tbody>
              {payments.length === 0 && (
                <tr><td colSpan={5} className="muted center">Платежей пока нет</td></tr>
              )}
              {payments.map((payment) => (
                <tr key={payment.id}>
                  <td>{formatDate(payment.createdAt)}</td>
                  <td><code>{payment.planCode}</code></td>
                  <td>{payment.provider}</td>
                  <td>{formatMoney(payment.amountCents, payment.currency)}</td>
                  <td><StatusBadge status={payment.status} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        <div className="panel-footer muted small">
          <ArrowUpRight size={14} />
          {providers?.stripeEnabled
            ? ' Stripe test mode включён. Mock остаётся доступен для локальной проверки.'
            : ' Stripe не настроен: задайте STRIPE_ENABLED=true, STRIPE_SECRET_KEY и STRIPE_WEBHOOK_SECRET в .env. Mock работает всегда.'}
        </div>
      </section>
    </div>
  );
}

function StatusBadge({ status }: { status: string }) {
  const tone = status === 'SUCCEEDED' ? 'success' : status === 'FAILED' || status === 'CANCELED' ? 'danger' : 'neutral';
  return <span className={`badge badge-${tone}`}>{status}</span>;
}
