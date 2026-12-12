import { useState } from 'react';
import { BookOpen, Braces, ExternalLink, Image, KeyRound, Mic, MessageSquare, Sparkles, Volume2 } from 'lucide-react';

const tabs = [
  { id: 'chat', label: 'Chat', icon: MessageSquare },
  { id: 'voice', label: 'Voice', icon: Mic },
  { id: 'embeddings', label: 'Embeddings', icon: Braces },
  { id: 'images', label: 'Images', icon: Image },
  { id: 'keys', label: 'API keys', icon: KeyRound }
];

const code: Record<string, string> = {
  chat: `curl http://localhost/v1/chat/completions \\
  -H "Authorization: Bearer nx_..." \\
  -H "Content-Type: application/json" \\
  -d '{
    "model": "nexus/chat",
    "messages": [{"role": "user", "content": "Привет!"}],
    "stream": true
  }'`,
  voice: `# Speech-to-text
curl http://localhost/v1/audio/transcriptions \\
  -H "Authorization: Bearer nx_..." \\
  -F "file=@recording.webm" \\
  -F "model=nexus/whisper" \\
  -F "language=ru"

# Text-to-speech
curl http://localhost/v1/audio/speech \\
  -H "Authorization: Bearer nx_..." \\
  -H "Content-Type: application/json" \\
  -d '{"model":"nexus/tts","input":"Привет!","voice":"default"}' \\
  --output speech.wav`,
  embeddings: `curl http://localhost/v1/embeddings \\
  -H "Authorization: Bearer nx_..." \\
  -H "Content-Type: application/json" \\
  -d '{"model":"nexus/embed","input":["первый текст","второй текст"]}'`,
  images: `curl http://localhost/v1/images/generations \\
  -H "Authorization: Bearer nx_..." \\
  -H "Content-Type: application/json" \\
  -d '{"model":"nexus/image","prompt":"neon city at night","n":1,"size":"512x512"}'`,
  keys: `curl http://localhost/v1/models \\
  -H "Authorization: Bearer nx_..."

# Создать ключ можно в консоли: /keys
# Или через JWT:
curl http://localhost/api/v1/users/me/api-keys \\
  -H "Authorization: Bearer <keycloak-jwt>" \\
  -H "Content-Type: application/json" \\
  -d '{"name":"Production bot"}'`
};

export default function Docs() {
  const [tab, setTab] = useState('chat');

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <span className="eyebrow">Документация</span>
          <h1>API за пять минут</h1>
          <p className="muted">
            NexusAI совместим с OpenAI SDK. Меняйте <code>baseURL</code> и ключ — остальной код работает.
          </p>
        </div>
        <a className="button button-primary" href="/swagger-ui.html" target="_blank" rel="noreferrer">
          <BookOpen size={16} /> Swagger UI <ExternalLink size={14} />
        </a>
      </div>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2>Подключение</h2>
            <p className="muted">Любой OpenAI-совместимый клиент</p>
          </div>
        </div>
        <div className="docs-grid">
          <div>
            <h3>Base URL</h3>
            <pre className="code-block">http://localhost/v1</pre>
            <h3>Авторизация</h3>
            <pre className="code-block">Authorization: Bearer nx_...</pre>
            <p className="muted small">
              Для браузерной консоли используется Keycloak JWT. Для серверных интеграций создайте
              API-ключ на странице «API-ключи».
            </p>
          </div>
          <div>
            <h3>OpenAI Python SDK</h3>
            <pre className="code-block">{`from openai import OpenAI

client = OpenAI(
    base_url="http://localhost/v1",
    api_key="nx_..."
)

response = client.chat.completions.create(
    model="nexus/chat",
    messages=[{"role": "user", "content": "Привет!"}]
)
print(response.choices[0].message.content)`}</pre>
          </div>
        </div>
      </section>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2>Endpoints</h2>
            <p className="muted">Единый формат ошибок и usage</p>
          </div>
        </div>
        <div className="docs-tabs">
          {tabs.map((item) => (
            <button
              key={item.id}
              className={`docs-tab ${tab === item.id ? 'active' : ''}`}
              onClick={() => setTab(item.id)}
            >
              <item.icon size={15} /> {item.label}
            </button>
          ))}
        </div>
        <pre className="code-block code-large">{code[tab]}</pre>
      </section>

      <div className="docs-grid">
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2><Sparkles size={18} /> Модели</h2>
              <p className="muted">Каталог и возможности</p>
            </div>
          </div>
          <ul className="check-list">
            <li><code>nexus/chat</code> — mock, работает без ключей</li>
            <li><code>nexus/chat-pro</code> — OpenRouter GPT-4o mini</li>
            <li><code>nexus/chat-max</code> — OpenRouter Claude 3.5 Sonnet</li>
            <li><code>nexus/local</code> — Ollama Llama 3.2</li>
            <li><code>nexus/whisper</code> — mock STT</li>
            <li><code>nexus/whisper-local</code> — faster-whisper</li>
            <li><code>nexus/tts</code> / <code>nexus/tts-local</code> — TTS</li>
            <li><code>nexus/embed</code> / <code>nexus/image</code> — mock</li>
          </ul>
        </section>
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2><Volume2 size={18} /> Ошибки</h2>
              <p className="muted">OpenAI-style error object</p>
            </div>
          </div>
          <pre className="code-block">{`{
  "error": {
    "message": "Insufficient token balance: required 1200, available 300",
    "type": "insufficient_quota",
    "code": "insufficient_quota"
  }
}`}</pre>
          <p className="muted small">
            Коды: <code>invalid_request_error</code>, <code>model_not_found</code>,
            <code>insufficient_quota</code>, <code>rate_limit_exceeded</code>,
            <code>provider_unavailable</code>.
          </p>
        </section>
      </div>
    </div>
  );
}
