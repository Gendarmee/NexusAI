import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  Activity,
  ArrowRight,
  BookOpen,
  Braces,
  Check,
  CreditCard,
  Image,
  Mic,
  MessageSquare,
  ShieldCheck,
  Sparkles,
  Zap
} from 'lucide-react';
import { useAuth } from '../AuthContext';
import { api } from '../lib/api';
import { formatMoney, formatTokens } from '../lib/format';
import type { Plan } from '../lib/types';

const features = [
  {
    icon: MessageSquare,
    title: 'Чат и стриминг',
    text: 'OpenAI-совместимый /v1/chat/completions с SSE, историей диалогов и выбором модели.'
  },
  {
    icon: Mic,
    title: 'Голос',
    text: 'Распознавание речи через локальный Whisper или OpenAI и синтез речи через локальный TTS.'
  },
  {
    icon: Image,
    title: 'Изображения и embeddings',
    text: 'Генерация изображений, эмбеддинги и мультимодальные сообщения в одном API.'
  },
  {
    icon: CreditCard,
    title: 'Биллинг токенов',
    text: 'Баланс, резервирование токенов, подписки, Stripe и mock-платежи для локальной разработки.'
  },
  {
    icon: Braces,
    title: 'API-ключи',
    text: 'Ключи вида nx_… с хешированием, отзывом, кэшем и лимитами на уровне Gateway.'
  },
  {
    icon: Activity,
    title: 'Observability',
    text: 'Prometheus, Loki, Tempo, Grafana и единый Alloy: метрики, логи и трейсы из коробки.'
  }
];

const modelChips = ['nexus/chat', 'nexus/chat-pro', 'nexus/local', 'nexus/whisper', 'nexus/tts', 'nexus/embed', 'nexus/image'];

export default function Landing() {
  const { authenticated } = useAuth();
  const [plans, setPlans] = useState<Plan[]>([]);

  useEffect(() => {
    api
      .listPlans()
      .then(setPlans)
      .catch(() => undefined);
  }, []);

  return (
    <div className="landing">
      <header className="landing-header">
        <Link to="/" className="brand">
          <span className="brand-mark">
            <Sparkles size={20} />
          </span>
          <span>
            Nexus<span className="brand-accent">AI</span>
          </span>
        </Link>
        <nav className="landing-nav">
          <a href="#features">Возможности</a>
          <a href="#pricing">Тарифы</a>
          <Link to="/docs">API</Link>
        </nav>
        <div className="landing-actions">
          {authenticated ? (
            <Link to="/chat" className="button button-primary">
              Открыть консоль <ArrowRight size={16} />
            </Link>
          ) : (
            <Link to="/chat" className="button button-primary">
              Начать бесплатно <ArrowRight size={16} />
            </Link>
          )}
        </div>
      </header>

      <section className="hero">
        <div className="hero-glow" />
        <div className="hero-badge">
          <span className="status-dot" /> OpenAI-совместимый AI-провайдер
        </div>
        <h1>
          Один API для всех
          <br />
          <span className="gradient-text">нейросетей</span>
        </h1>
        <p className="hero-sub">
          Чат, голос, изображения и embeddings через единый интерфейс. OpenRouter, локальные модели
          или mock-провайдер — переключайте одной строкой в запросе.
        </p>
        <div className="hero-actions">
          <Link to="/chat" className="button button-primary button-large">
            Попробовать в консоли <ArrowRight size={18} />
          </Link>
          <Link to="/docs" className="button button-secondary button-large">
            <BookOpen size={18} /> Документация
          </Link>
        </div>
        <div className="hero-terminal">
          <div className="terminal-bar">
            <span className="terminal-dot red" />
            <span className="terminal-dot yellow" />
            <span className="terminal-dot green" />
            <span className="terminal-title">curl</span>
          </div>
          <pre>{`curl http://localhost/v1/chat/completions \\
  -H "Authorization: Bearer nx_..." \\
  -H "Content-Type: application/json" \\
  -d '{"model":"nexus/chat","messages":[{"role":"user","content":"Привет!"}],"stream":true}'`}</pre>
        </div>
        <div className="model-strip">
          {modelChips.map((model) => (
            <span key={model} className="chip">{model}</span>
          ))}
        </div>
      </section>

      <section id="features" className="section">
        <div className="section-heading">
          <span className="eyebrow">Платформа</span>
          <h2>Всё, что нужно AI-продукту</h2>
          <p>Не просто прокси: биллинг, лимиты, ключи, история и наблюдаемость уже внутри.</p>
        </div>
        <div className="feature-grid">
          {features.map((feature) => (
            <div className="feature-card" key={feature.title}>
              <div className="feature-icon">
                <feature.icon size={22} />
              </div>
              <h3>{feature.title}</h3>
              <p>{feature.text}</p>
            </div>
          ))}
        </div>
      </section>

      <section className="section split-section">
        <div>
          <span className="eyebrow">Архитектура</span>
          <h2>Микросервисы, которые не страшно развивать</h2>
          <p className="muted">
            Gateway на Spring Cloud Gateway, Keycloak, User, Billing, Payment и Chat сервисы,
            PostgreSQL, Kafka, Redis и полный observability-стек.
          </p>
          <ul className="check-list">
            <li><Check size={16} /> JWT и API-ключи на входе</li>
            <li><Check size={16} /> Резервирование токенов до запроса</li>
            <li><Check size={16} /> Идемпотентные платежи и outbox</li>
            <li><Check size={16} /> Трейсы W3C и корреляция логов</li>
          </ul>
        </div>
        <div className="architecture-card">
          <div className="architecture-row">
            <span className="arch-node">Web console</span>
            <ArrowRight size={16} />
            <span className="arch-node accent">Gateway</span>
          </div>
          <div className="architecture-grid">
            <span className="arch-node">User</span>
            <span className="arch-node">Billing</span>
            <span className="arch-node">Payment</span>
            <span className="arch-node">Chat</span>
          </div>
          <div className="architecture-row muted-row">
            <span>Keycloak</span>
            <span>PostgreSQL</span>
            <span>Kafka</span>
            <span>Redis</span>
          </div>
          <div className="architecture-row muted-row">
            <span>Prometheus</span>
            <span>Loki</span>
            <span>Tempo</span>
            <span>Grafana</span>
          </div>
        </div>
      </section>

      <section id="pricing" className="section">
        <div className="section-heading">
          <span className="eyebrow">Тарифы</span>
          <h2>Прозрачные токены</h2>
          <p>Начните с бесплатного плана. Платные планы можно оплатить mock-платежом локально или Stripe.</p>
        </div>
        <div className="pricing-grid">
          {(plans.length > 0 ? plans : fallbackPlans).map((plan) => (
            <div className={`pricing-card ${plan.code === 'PRO' ? 'pricing-featured' : ''}`} key={plan.code}>
              {plan.code === 'PRO' && <div className="pricing-badge">Популярный</div>}
              <h3>{plan.name}</h3>
              <div className="pricing-price">
                {plan.priceCents === 0 ? 'Бесплатно' : formatMoney(plan.priceCents, plan.currency)}
                {plan.priceCents > 0 && <span>/ {plan.durationDays} дней</span>}
              </div>
              <div className="pricing-tokens">{formatTokens(plan.tokens)} токенов</div>
              <ul className="check-list">
                {plan.features.map((feature) => (
                  <li key={feature}><Check size={15} /> {feature}</li>
                ))}
              </ul>
              <Link to="/billing" className={`button ${plan.code === 'PRO' ? 'button-primary' : 'button-secondary'} button-block`}>
                Выбрать {plan.name}
              </Link>
            </div>
          ))}
        </div>
      </section>

      <section className="cta-section">
        <div>
          <h2>Готовы подключить свой AI-продукт?</h2>
          <p>Поднимите весь стек одной командой и получите первый ответ за минуту.</p>
        </div>
        <Link to="/chat" className="button button-primary button-large">
          Открыть консоль <ArrowRight size={18} />
        </Link>
      </section>

      <footer className="landing-footer">
        <div className="brand">
          <span className="brand-mark"><Sparkles size={18} /></span>
          <span>Nexus<span className="brand-accent">AI</span></span>
        </div>
        <div className="footer-links">
          <Link to="/docs">API</Link>
          <a href="#pricing">Тарифы</a>
          <span className="muted">© {new Date().getFullYear()} NexusAI</span>
        </div>
        <div className="footer-badges">
          <span><ShieldCheck size={14} /> Keycloak</span>
          <span><Zap size={14} /> SSE streaming</span>
        </div>
      </footer>
    </div>
  );
}

const fallbackPlans: Plan[] = [
  {
    code: 'FREE', name: 'Free', description: 'Demo', priceCents: 0, currency: 'USD',
    tokens: 100_000, durationDays: 30, active: true, sortOrder: 0,
    features: ['100 000 токенов в месяц', 'Mock и локальные модели', 'Демо распознавания речи']
  },
  {
    code: 'PRO', name: 'Pro', description: 'Everyday', priceCents: 1900, currency: 'USD',
    tokens: 5_000_000, durationDays: 30, active: true, sortOrder: 10,
    features: ['5 000 000 токенов', 'OpenRouter frontier-модели', 'Голос, изображения, embeddings']
  },
  {
    code: 'ULTRA', name: 'Ultra', description: 'Scale', priceCents: 7900, currency: 'USD',
    tokens: 25_000_000, durationDays: 30, active: true, sortOrder: 20,
    features: ['25 000 000 токенов', 'Приоритетная маршрутизация', 'Все модальности']
  }
];
