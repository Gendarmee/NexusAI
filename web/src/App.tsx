import { useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider, useAuth } from './AuthContext';
import { ToastProvider } from './components/Toast';
import Layout from './components/Layout';
import Landing from './pages/Landing';
import Chat from './pages/Chat';
import Dashboard from './pages/Dashboard';
import Billing from './pages/Billing';
import ApiKeys from './pages/ApiKeys';
import Admin from './pages/Admin';
import Settings from './pages/Settings';
import Docs from './pages/Docs';
import MockCheckout from './pages/MockCheckout';
import { Loader2, Sparkles } from 'lucide-react';

function Splash() {
  return (
    <div className="splash">
      <div className="splash-logo">
        <Sparkles size={28} />
      </div>
      <div className="splash-text">NexusAI</div>
      <div className="splash-sub">Загружаем консоль…</div>
    </div>
  );
}

function LoginGate() {
  const { login } = useAuth();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!username.trim() || !password || busy) return;
    setBusy(true);
    setError(null);
    try {
      await login(username.trim(), password);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Не удалось войти');
    } finally {
      setBusy(false);
    }
  }

  function fillDemo(kind: 'demo' | 'admin') {
    setUsername(kind);
    setPassword(kind);
    setError(null);
  }

  return (
    <div className="login-gate">
      <div className="login-card">
        <div className="brand brand-center">
          <span className="brand-mark">
            <Sparkles size={20} />
          </span>
          <span>
            Nexus<span className="brand-accent">AI</span>
          </span>
        </div>
        <h1>Вход в NexusAI</h1>
        <p className="muted">
          Один аккаунт для чата, голоса, embeddings и изображений.
        </p>

        <form className="login-form" onSubmit={submit}>
          <label className="login-field">
            <span>Логин</span>
            <input
              name="username"
              autoComplete="username"
              autoFocus
              value={username}
              onChange={(event) => setUsername(event.target.value)}
              placeholder="demo"
            />
          </label>
          <label className="login-field">
            <span>Пароль</span>
            <input
              name="password"
              type="password"
              autoComplete="current-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              placeholder="••••••"
            />
          </label>
          {error && <div className="login-error" role="alert">{error}</div>}
          <button
            className="button button-primary button-block"
            type="submit"
            disabled={busy || !username.trim() || !password}
          >
            {busy ? <Loader2 size={16} className="spin" /> : null}
            {busy ? 'Входим…' : 'Войти'}
          </button>
        </form>

        <div className="login-demo">
          <span>Демо:</span>
          <button type="button" onClick={() => fillDemo('demo')}>demo / demo</button>
          <button type="button" onClick={() => fillDemo('admin')}>admin / admin</button>
        </div>
        <div className="login-hint">
          Пароль проверяется в Keycloak, но вы остаётесь в интерфейсе NexusAI.
        </div>
      </div>
    </div>
  );
}

function Protected() {
  const { ready, authenticated } = useAuth();
  if (!ready) return <Splash />;
  if (!authenticated) return <LoginGate />;
  return <Layout />;
}

function AppRoutes() {
  const { ready } = useAuth();
  if (!ready) return <Splash />;

  return (
    <Routes>
      <Route path="/" element={<Landing />} />
      <Route element={<Protected />}>
        <Route path="/chat" element={<Chat />} />
        <Route path="/dashboard" element={<Dashboard />} />
        <Route path="/billing" element={<Billing />} />
        <Route path="/keys" element={<ApiKeys />} />
        <Route path="/admin" element={<Admin />} />
        <Route path="/settings" element={<Settings />} />
        <Route path="/docs" element={<Docs />} />
        <Route path="/checkout/mock/:paymentId" element={<MockCheckout />} />
      </Route>
      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}

export default function App() {
  return (
    <ToastProvider>
      <AuthProvider>
        <AppRoutes />
      </AuthProvider>
    </ToastProvider>
  );
}
