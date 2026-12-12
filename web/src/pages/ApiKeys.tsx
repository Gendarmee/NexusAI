import { useEffect, useState } from 'react';
import { Check, Copy, KeyRound, Loader2, Plus, ShieldCheck, Trash2, X } from 'lucide-react';
import { api, errorMessage } from '../lib/api';
import { formatDateTime } from '../lib/format';
import type { ApiKey, CreatedApiKey } from '../lib/types';
import { useToast } from '../components/Toast';

export default function ApiKeys() {
  const [keys, setKeys] = useState<ApiKey[]>([]);
  const [loading, setLoading] = useState(true);
  const [showCreate, setShowCreate] = useState(false);
  const [name, setName] = useState('My app');
  const [creating, setCreating] = useState(false);
  const [created, setCreated] = useState<CreatedApiKey | null>(null);
  const [copied, setCopied] = useState(false);
  const toast = useToast();

  async function load() {
    setLoading(true);
    try {
      setKeys(await api.listApiKeys());
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    load();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function createKey() {
    if (!name.trim()) return;
    setCreating(true);
    try {
      const key = await api.createApiKey(name.trim());
      setCreated(key);
      setShowCreate(false);
      setName('My app');
      await load();
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setCreating(false);
    }
  }

  async function revoke(id: string) {
    try {
      await api.revokeApiKey(id);
      toast.push('Ключ отозван', 'success');
      await load();
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    }
  }

  async function copy(value: string) {
    await navigator.clipboard.writeText(value);
    setCopied(true);
    window.setTimeout(() => setCopied(false), 1500);
  }

  const curlExample = `curl http://localhost/v1/chat/completions \\
  -H "Authorization: Bearer ${created?.key ?? 'nx_...'}" \\
  -H "Content-Type: application/json" \\
  -d '{"model":"nexus/chat","messages":[{"role":"user","content":"Привет!"}]}'`;

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <span className="eyebrow">Доступ</span>
          <h1>API-ключи</h1>
          <p className="muted">
            Ключи работают с любым OpenAI SDK: укажите <code>baseURL</code> и ключ <code>nx_…</code>.
          </p>
        </div>
        <button className="button button-primary" onClick={() => setShowCreate(true)}>
          <Plus size={16} /> Создать ключ
        </button>
      </div>

      <div className="stats-grid stats-grid-3">
        <div className="stat-card stat-violet">
          <div className="stat-icon"><KeyRound size={20} /></div>
          <div className="stat-label">Активных ключей</div>
          <div className="stat-value">{keys.filter((key) => !key.revokedAt).length}</div>
          <div className="stat-hint">лимит 20 на пользователя</div>
        </div>
        <div className="stat-card stat-emerald">
          <div className="stat-icon"><ShieldCheck size={20} /></div>
          <div className="stat-label">Хранение</div>
          <div className="stat-value">HMAC-SHA256</div>
          <div className="stat-hint">полный ключ показывается один раз</div>
        </div>
        <div className="stat-card stat-cyan">
          <div className="stat-icon"><Check size={20} /></div>
          <div className="stat-label">Кэш проверки</div>
          <div className="stat-value">60 сек</div>
          <div className="stat-hint">Redis в Gateway</div>
        </div>
      </div>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2>Ваши ключи</h2>
            <p className="muted">Отзовите ключ, если он попал не в те руки.</p>
          </div>
        </div>
        {loading ? (
          <div className="page-loading"><span className="spinner" /> Загружаем ключи…</div>
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Название</th>
                  <th>Ключ</th>
                  <th>Создан</th>
                  <th>Последнее использование</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {keys.length === 0 && (
                  <tr><td colSpan={5} className="muted center">Ключей пока нет. Создайте первый.</td></tr>
                )}
                {keys.map((key) => (
                  <tr key={key.id} className={key.revokedAt ? 'row-muted' : ''}>
                    <td><strong>{key.name}</strong></td>
                    <td><code>{key.prefix}…{key.last4}</code></td>
                    <td>{formatDateTime(key.createdAt)}</td>
                    <td>{key.lastUsedAt ? formatDateTime(key.lastUsedAt) : '—'}</td>
                    <td className="right">
                      {key.revokedAt ? (
                        <span className="badge badge-neutral">Отозван</span>
                      ) : (
                        <button className="icon-button danger" onClick={() => revoke(key.id)} title="Отозвать">
                          <Trash2 size={15} />
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="panel code-panel">
        <div className="panel-header">
          <div>
            <h2>Быстрый старт</h2>
            <p className="muted">OpenAI-совместимый endpoint</p>
          </div>
          <button className="button button-secondary button-small" onClick={() => copy(curlExample)}>
            {copied ? <Check size={14} /> : <Copy size={14} />} {copied ? 'Скопировано' : 'Копировать'}
          </button>
        </div>
        <pre className="code-block">{curlExample}</pre>
        <div className="panel-footer muted small">
          Base URL: <code>{window.location.origin}/v1</code> · Модели: <code>GET /v1/models</code>
        </div>
      </section>

      {showCreate && (
        <div className="modal-backdrop" onClick={() => setShowCreate(false)}>
          <div className="modal" onClick={(event) => event.stopPropagation()}>
            <div className="modal-header">
              <h2>Новый API-ключ</h2>
              <button className="icon-button" onClick={() => setShowCreate(false)}><X size={18} /></button>
            </div>
            <p className="muted">Дайте ключу понятное имя — например, «Production bot».</p>
            <label className="field">
              <span>Название</span>
              <input value={name} onChange={(event) => setName(event.target.value)} maxLength={80} autoFocus />
            </label>
            <div className="modal-actions">
              <button className="button button-secondary" onClick={() => setShowCreate(false)}>Отмена</button>
              <button className="button button-primary" onClick={createKey} disabled={creating || !name.trim()}>
                {creating ? <Loader2 size={16} className="spin" /> : <Plus size={16} />} Создать
              </button>
            </div>
          </div>
        </div>
      )}

      {created && (
        <div className="modal-backdrop" onClick={() => setCreated(null)}>
          <div className="modal modal-wide" onClick={(event) => event.stopPropagation()}>
            <div className="modal-header">
              <h2>Ключ создан</h2>
              <button className="icon-button" onClick={() => setCreated(null)}><X size={18} /></button>
            </div>
            <p className="warning-text">
              Скопируйте ключ сейчас. После закрытия окна полное значение восстановить нельзя.
            </p>
            <div className="created-key">
              <code>{created.key}</code>
              <button className="button button-primary button-small" onClick={() => copy(created.key)}>
                {copied ? <Check size={14} /> : <Copy size={14} />} {copied ? 'Скопировано' : 'Копировать'}
              </button>
            </div>
            <pre className="code-block">{curlExample}</pre>
            <div className="modal-actions">
              <button className="button button-primary" onClick={() => setCreated(null)}>Готово</button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
