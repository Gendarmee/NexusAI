import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom';
import {
  Activity,
  BarChart3,
  BookOpen,
  Bot,
  CreditCard,
  KeyRound,
  LayoutDashboard,
  LogOut,
  Menu,
  Settings,
  Shield,
  Sparkles,
  X
} from 'lucide-react';
import { useAuth } from '../AuthContext';
import { api } from '../lib/api';
import { formatTokens } from '../lib/format';
import type { BillingOverview } from '../lib/types';

const navItems = [
  { to: '/chat', label: 'Чат', icon: Bot },
  { to: '/dashboard', label: 'Обзор', icon: LayoutDashboard },
  { to: '/billing', label: 'Тарифы и баланс', icon: CreditCard },
  { to: '/keys', label: 'API-ключи', icon: KeyRound },
  { to: '/docs', label: 'Документация', icon: BookOpen },
  { to: '/settings', label: 'Настройки', icon: Settings }
];

export default function Layout() {
  const { profile, isAdmin, logout } = useAuth();
  const [overview, setOverview] = useState<BillingOverview | null>(null);
  const [menuOpen, setMenuOpen] = useState(false);
  const location = useLocation();
  const navigate = useNavigate();

  useEffect(() => {
    setMenuOpen(false);
    api
      .billingOverview()
      .then(setOverview)
      .catch(() => undefined);
  }, [location.pathname]);

  return (
    <div className={`app-shell ${location.pathname.startsWith('/chat') ? 'app-chat' : ''}`}>
      <aside className={`sidebar ${menuOpen ? 'sidebar-open' : ''}`}>
        <div className="brand" onClick={() => navigate('/')}>
          <span className="brand-mark">
            <Sparkles size={20} />
          </span>
          <span>
            Nexus<span className="brand-accent">AI</span>
          </span>
        </div>

        <nav className="nav">
          {navItems.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
            >
              <item.icon size={18} />
              <span>{item.label}</span>
            </NavLink>
          ))}
          {isAdmin && (
            <NavLink
              to="/admin"
              className={({ isActive }) => `nav-item ${isActive ? 'active' : ''}`}
            >
              <Shield size={18} />
              <span>Админка</span>
            </NavLink>
          )}
        </nav>

        <div className="sidebar-card">
          <div className="sidebar-card-label">
            <Activity size={14} /> Баланс токенов
          </div>
          <div className="sidebar-balance">{formatTokens(overview?.balance.available)}</div>
          <div className="sidebar-plan">{overview?.plan?.name ?? 'Free'} · до {overview?.subscription?.currentPeriodEnd ? new Date(overview.subscription.currentPeriodEnd).toLocaleDateString('ru-RU') : '—'}</div>
          <button className="button button-ghost button-small" onClick={() => navigate('/billing')}>
            Управление подпиской
          </button>
        </div>

        <div className="sidebar-footer">
          <div className="avatar">{profile?.displayName?.slice(0, 1).toUpperCase() ?? 'N'}</div>
          <div className="sidebar-user">
            <strong>{profile?.displayName ?? 'Nexus user'}</strong>
            <span>{profile?.email}</span>
          </div>
          <button className="icon-button" onClick={() => logout()} title="Выйти">
            <LogOut size={16} />
          </button>
        </div>
      </aside>

      {menuOpen && <div className="sidebar-backdrop" onClick={() => setMenuOpen(false)} />}

      <div className="main-area">
        <header className="topbar">
          <button
            className="icon-button mobile-menu"
            onClick={() => setMenuOpen((value) => !value)}
            aria-label={menuOpen ? 'Закрыть меню' : 'Открыть меню'}
            aria-expanded={menuOpen}
          >
            {menuOpen ? <X size={20} /> : <Menu size={20} />}
          </button>
          <div className="topbar-title">
            <BarChart3 size={16} />
            <span>AI provider console</span>
          </div>
          <div className="topbar-actions">
            <span className="status-dot" />
            <span className="muted">Все системы работают</span>
          </div>
        </header>
        <main className={`content ${location.pathname.startsWith('/chat') ? 'content-chat' : ''}`}>
          <Outlet />
        </main>
      </div>
    </div>
  );
}
