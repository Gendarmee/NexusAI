import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { ArrowLeft, CheckCircle2, CreditCard, Loader2, ShieldCheck, Sparkles } from 'lucide-react';
import { api, errorMessage } from '../lib/api';
import { formatMoney } from '../lib/format';
import type { Payment } from '../lib/types';
import { useToast } from '../components/Toast';

export default function MockCheckout() {
  const { paymentId } = useParams();
  const [payment, setPayment] = useState<Payment | null>(null);
  const [loading, setLoading] = useState(true);
  const [paying, setPaying] = useState(false);
  const [paid, setPaid] = useState(false);
  const navigate = useNavigate();
  const toast = useToast();

  useEffect(() => {
    if (!paymentId) return;
    api
      .payments(0, 50)
      .then((page) => setPayment(page.content.find((item) => item.id === paymentId) ?? null))
      .catch((error) => toast.push(errorMessage(error), 'error'))
      .finally(() => setLoading(false));
  }, [paymentId, toast]);

  async function pay() {
    if (!paymentId) return;
    setPaying(true);
    try {
      await api.completeMockPayment(paymentId);
      setPaid(true);
      toast.push('Подписка активирована. Квота токенов зачислена.', 'success');
      window.setTimeout(() => navigate('/billing?status=success'), 1200);
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setPaying(false);
    }
  }

  if (loading) {
    return <div className="page-loading"><span className="spinner" /> Проверяем платёж…</div>;
  }

  return (
    <div className="checkout-page">
      <div className="checkout-card">
        <Link to="/billing" className="text-link"><ArrowLeft size={15} /> Назад к тарифам</Link>
        <div className="checkout-icon">
          {paid ? <CheckCircle2 size={30} /> : <CreditCard size={30} />}
        </div>
        <span className="eyebrow">Mock checkout</span>
        <h1>{paid ? 'Оплачено' : 'Подтвердите платёж'}</h1>
        <p className="muted">
          Это локальный mock-платёж. В продакшене здесь будет Stripe Checkout или другой шлюз.
        </p>

        <div className="checkout-summary">
          <div>
            <span>Тариф</span>
            <strong>{payment?.planCode ?? '—'}</strong>
          </div>
          <div>
            <span>Сумма</span>
            <strong>{payment ? formatMoney(payment.amountCents, payment.currency) : '—'}</strong>
          </div>
          <div>
            <span>Провайдер</span>
            <strong>{payment?.provider ?? 'MOCK'}</strong>
          </div>
          <div>
            <span>ID платежа</span>
            <code>{paymentId?.slice(0, 8)}</code>
          </div>
        </div>

        {paid ? (
          <div className="checkout-success">
            <CheckCircle2 size={20} /> Подписка активирована, квота токенов зачислена
          </div>
        ) : (
          <button className="button button-primary button-block button-large" onClick={pay} disabled={paying}>
            {paying ? <Loader2 size={18} className="spin" /> : <Sparkles size={18} />}
            {paying ? 'Обрабатываем…' : 'Оплатить mock-платежом'}
          </button>
        )}

        <div className="checkout-note">
          <ShieldCheck size={15} /> Данные карты не запрашиваются. Платёж идемпотентен.
        </div>
      </div>
    </div>
  );
}
