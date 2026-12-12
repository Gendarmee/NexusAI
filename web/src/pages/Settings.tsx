import { useEffect, useState } from 'react';
import { Check, LogOut, Save, Shield, UserRound } from 'lucide-react';
import { useAuth } from '../AuthContext';
import { api, errorMessage } from '../lib/api';
import { formatDate } from '../lib/format';
import { useToast } from '../components/Toast';

export default function Settings() {
  const { profile, refreshProfile, logout } = useAuth();
  const [displayName, setDisplayName] = useState('');
  const [avatarUrl, setAvatarUrl] = useState('');
  const [locale, setLocale] = useState('ru');
  const [timezone, setTimezone] = useState('Europe/Moscow');
  const [saving, setSaving] = useState(false);
  const toast = useToast();

  useEffect(() => {
    if (!profile) return;
    setDisplayName(profile.displayName ?? '');
    setAvatarUrl(profile.avatarUrl ?? '');
    setLocale(profile.locale ?? 'ru');
    setTimezone(profile.timezone ?? 'Europe/Moscow');
  }, [profile]);

  async function save() {
    setSaving(true);
    try {
      await api.updateProfile({ displayName, avatarUrl, locale, timezone });
      await refreshProfile();
      toast.push('Профиль сохранён', 'success');
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <span className="eyebrow">Аккаунт</span>
          <h1>Настройки профиля</h1>
          <p className="muted">Имя, аватар и локаль. Email и роли приходят из Keycloak.</p>
        </div>
      </div>

      <div className="settings-grid">
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2><UserRound size={18} /> Профиль</h2>
              <p className="muted">Отображается в консоли и истории</p>
            </div>
          </div>
          <div className="form-grid">
            <label className="field">
              <span>Отображаемое имя</span>
              <input value={displayName} onChange={(event) => setDisplayName(event.target.value)} maxLength={120} />
            </label>
            <label className="field">
              <span>URL аватара</span>
              <input
                value={avatarUrl}
                onChange={(event) => setAvatarUrl(event.target.value)}
                placeholder="https://…"
                maxLength={512}
              />
            </label>
            <label className="field">
              <span>Язык</span>
              <select value={locale} onChange={(event) => setLocale(event.target.value)}>
                <option value="ru">Русский</option>
                <option value="en">English</option>
                <option value="de">Deutsch</option>
              </select>
            </label>
            <label className="field">
              <span>Часовой пояс</span>
              <select value={timezone} onChange={(event) => setTimezone(event.target.value)}>
                <option value="Europe/Moscow">Europe/Moscow</option>
                <option value="Europe/Berlin">Europe/Berlin</option>
                <option value="UTC">UTC</option>
                <option value="America/New_York">America/New_York</option>
              </select>
            </label>
          </div>
          <div className="panel-actions">
            <button className="button button-primary" onClick={save} disabled={saving}>
              {saving ? <span className="spinner small" /> : <Save size={16} />} Сохранить
            </button>
          </div>
        </section>

        <section className="panel">
          <div className="panel-header">
            <div>
              <h2><Shield size={18} /> Аккаунт</h2>
              <p className="muted">Управляется Keycloak</p>
            </div>
          </div>
          <div className="info-list">
            <div><span>Email</span><strong>{profile?.email}</strong></div>
            <div><span>ID</span><code>{profile?.id}</code></div>
            <div><span>Роли</span><span className="badge-row">{profile?.roles.map((role) => <span key={role} className="badge badge-neutral">{role}</span>)}</span></div>
            <div><span>С нами с</span><strong>{formatDate(profile?.createdAt)}</strong></div>
            <div><span>Последний вход</span><strong>{profile?.lastSeenAt ? formatDate(profile.lastSeenAt) : '—'}</strong></div>
          </div>
          <div className="panel-actions">
            <button className="button button-secondary" onClick={() => logout()}>
              <LogOut size={16} /> Выйти
            </button>
          </div>
        </section>
      </div>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2><Check size={18} /> Безопасность</h2>
            <p className="muted">Пароль и MFA управляются в аккаунте Keycloak.</p>
          </div>
        </div>
        <div className="info-banner">
          <Shield size={18} />
          <div>
            <strong>Пароль проверяется напрямую в Keycloak</strong>
            <p className="muted">
              NexusAI не хранит пароль: он уходит в Keycloak в момент входа. Для смены пароля
              откройте аккаунт Keycloak и выберите «Account security».
            </p>
          </div>
        </div>
      </section>
    </div>
  );
}
