import { useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import ReactMarkdown from 'react-markdown';
import remarkGfm from 'remark-gfm';
import {
  Bot,
  Check,
  Copy,
  Loader2,
  MessageSquarePlus,
  Mic,
  Send,
  Sparkles,
  Square,
  Trash2,
  Volume2,
  VolumeX
} from 'lucide-react';
import { api, ApiRequestError, errorMessage, streamChat } from '../lib/api';
import { formatRelative, formatTokens } from '../lib/format';
import type { Conversation, ModelInfo, StreamUsage } from '../lib/types';
import { useToast } from '../components/Toast';

interface UiMessage {
  id: string;
  role: 'user' | 'assistant' | 'system';
  content: string;
  pending?: boolean;
  promptTokens?: number;
  completionTokens?: number;
}

const suggestions = [
  'Объясни, как устроен этот проект, простыми словами',
  'Напиши план запуска AI-продукта на 2 недели',
  'Сравни OpenRouter и локальные модели для стартапа',
  'Придумай 5 идей для голосового AI-ассистента'
];

export default function Chat() {
  const [models, setModels] = useState<ModelInfo[]>([]);
  const [conversations, setConversations] = useState<Conversation[]>([]);
  const [activeId, setActiveId] = useState<string | null>(null);
  const [messages, setMessages] = useState<UiMessage[]>([]);
  const [model, setModel] = useState('nexus/chat');
  const [input, setInput] = useState('');
  const [streaming, setStreaming] = useState(false);
  const [recording, setRecording] = useState(false);
  const [recordSeconds, setRecordSeconds] = useState(0);
  const [usage, setUsage] = useState<StreamUsage | null>(null);
  const [ttsLoading, setTtsLoading] = useState<string | null>(null);
  const [copied, setCopied] = useState<string | null>(null);
  const [quotaError, setQuotaError] = useState<string | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const recorderRef = useRef<MediaRecorder | null>(null);
  const chunksRef = useRef<Blob[]>([]);
  const timerRef = useRef<number | undefined>(undefined);
  const bottomRef = useRef<HTMLDivElement | null>(null);
  const toast = useToast();

  useEffect(() => {
    api
      .listModels()
      .then((list) => {
        setModels(list);
        const chat = list.find((item) => item.capabilities.includes('CHAT'));
        if (chat) setModel(chat.id);
      })
      .catch((error) => toast.push(errorMessage(error), 'error'));
    api
      .listConversations()
      .then(setConversations)
      .catch(() => undefined);
    return () => {
      abortRef.current?.abort();
      window.clearInterval(timerRef.current);
    };
  }, [toast]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' });
  }, [messages]);

  const chatModels = models.filter((item) => item.capabilities.includes('CHAT'));
  const activeConversation = conversations.find((item) => item.id === activeId);

  async function startNewChat() {
    try {
      const conversation = await api.createConversation({ title: 'New chat', model });
      setConversations((current) => [conversation, ...current]);
      setActiveId(conversation.id);
      setMessages([]);
      setUsage(null);
      setInput('');
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    }
  }

  async function openConversation(id: string) {
    if (streaming) return;
    try {
      const detail = await api.getConversation(id);
      setActiveId(id);
      setMessages(
        detail.messages.map((message) => ({
          id: message.id,
          role: message.role === 'assistant' ? 'assistant' : message.role === 'system' ? 'system' : 'user',
          content: toText(message.content),
          promptTokens: message.promptTokens,
          completionTokens: message.completionTokens
        }))
      );
      if (detail.conversation.model) setModel(detail.conversation.model);
      setUsage(null);
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    }
  }

  async function deleteConversation(id: string) {
    try {
      await api.deleteConversation(id);
      setConversations((current) => current.filter((item) => item.id !== id));
      if (activeId === id) {
        setActiveId(null);
        setMessages([]);
      }
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    }
  }

  async function send(text = input) {
    const content = text.trim();
    if (!content || streaming) return;

    let conversationId = activeId;
    try {
      if (!conversationId) {
        const conversation = await api.createConversation({
          title: content.slice(0, 80),
          model
        });
        conversationId = conversation.id;
        setActiveId(conversation.id);
        setConversations((current) => [conversation, ...current]);
      }

      setInput('');
      setUsage(null);
      setQuotaError(null);
      const userMessage: UiMessage = {
        id: crypto.randomUUID(),
        role: 'user',
        content
      };
      const assistantId = crypto.randomUUID();
      setMessages((current) => [
        ...current,
        userMessage,
        { id: assistantId, role: 'assistant', content: '', pending: true }
      ]);
      setStreaming(true);

      const controller = new AbortController();
      abortRef.current = controller;

      await streamChat(
        {
          model,
          messages: [{ role: 'user', content }],
          conversation_id: conversationId,
          max_tokens: 1024,
          temperature: 0.7
        },
        {
          signal: controller.signal,
          onDelta: (delta) => {
            setMessages((current) =>
              current.map((message) =>
                message.id === assistantId
                  ? { ...message, content: message.content + delta }
                  : message
              )
            );
          },
          onUsage: (value) => setUsage(value)
        }
      );

      setMessages((current) =>
        current.map((message) =>
          message.id === assistantId ? { ...message, pending: false } : message
        )
      );
      api.listConversations().then(setConversations).catch(() => undefined);
    } catch (error) {
      if ((error as Error).name === 'AbortError') {
        setMessages((current) =>
          current.map((message) =>
            message.pending ? { ...message, pending: false } : message
          )
        );
        toast.push('Генерация остановлена', 'info');
      } else if (error instanceof ApiRequestError && error.status === 402) {
        const message = 'Токены закончились. Выберите тариф или дождитесь продления подписки.';
        setQuotaError(error.message || message);
        toast.push(message, 'error');
        setMessages((current) =>
          current.map((item) =>
            item.pending
              ? { ...item, pending: false, content: message }
              : item
          )
        );
      } else {
        toast.push(errorMessage(error), 'error');
        setMessages((current) =>
          current.map((message) =>
            message.pending
              ? {
                  ...message,
                  pending: false,
                  content:
                    message.content ||
                    `Не удалось получить ответ.\n\n> ${errorMessage(error)}`
                }
              : message
          )
        );
      }
    } finally {
      setStreaming(false);
      abortRef.current = null;
    }
  }

  async function toggleRecording() {
    if (recording) {
      recorderRef.current?.stop();
      return;
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      toast.push('Браузер не поддерживает запись с микрофона', 'error');
      return;
    }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      const mimeType = MediaRecorder.isTypeSupported('audio/webm;codecs=opus')
        ? 'audio/webm;codecs=opus'
        : '';
      const recorder = new MediaRecorder(stream, mimeType ? { mimeType } : undefined);
      chunksRef.current = [];
      recorder.ondataavailable = (event) => {
        if (event.data.size > 0) chunksRef.current.push(event.data);
      };
      recorder.onstop = async () => {
        stream.getTracks().forEach((track) => track.stop());
        window.clearInterval(timerRef.current);
        setRecording(false);
        const blob = new Blob(chunksRef.current, { type: recorder.mimeType || 'audio/webm' });
        if (blob.size < 1200) {
          toast.push('Запись слишком короткая', 'error');
          return;
        }
        try {
          let result;
          try {
            result = await api.transcribe(blob, 'nexus/whisper-local', 'ru');
          } catch {
            result = await api.transcribe(blob, 'nexus/whisper', 'ru');
          }
          if (result.text) {
            setInput((current) => (current ? `${current} ${result.text}` : result.text));
            toast.push('Речь распознана', 'success');
          }
        } catch (error) {
          toast.push(errorMessage(error), 'error');
        }
      };
      recorder.start();
      recorderRef.current = recorder;
      setRecording(true);
      setRecordSeconds(0);
      timerRef.current = window.setInterval(() => setRecordSeconds((value) => value + 1), 1000);
    } catch {
      toast.push('Нет доступа к микрофону', 'error');
    }
  }

  async function speak(message: UiMessage) {
    if (ttsLoading) return;
    setTtsLoading(message.id);
    const text = message.content.slice(0, 4000);
    const voice = /[А-Яа-яЁё]/.test(text) ? 'ru' : 'en';
    try {
      let blob: Blob;
      try {
        blob = await api.speak(text, 'nexus/tts-local', voice);
      } catch {
        blob = await api.speak(text, 'nexus/tts', 'default');
      }
      const url = URL.createObjectURL(blob);
      const audio = new Audio(url);
      audio.onended = () => URL.revokeObjectURL(url);
      await audio.play();
    } catch (error) {
      toast.push(errorMessage(error), 'error');
    } finally {
      setTtsLoading(null);
    }
  }

  async function copy(message: UiMessage) {
    await navigator.clipboard.writeText(message.content);
    setCopied(message.id);
    window.setTimeout(() => setCopied(null), 1500);
  }

  return (
    <div className="chat-page">
      <aside className="chat-sidebar">
        <div className="chat-sidebar-header">
          <div>
            <span className="eyebrow">Диалоги</span>
            <h2>История</h2>
          </div>
          <button className="icon-button icon-button-accent" onClick={startNewChat} title="Новый чат">
            <MessageSquarePlus size={18} />
          </button>
        </div>
        <div className="conversation-list">
          {conversations.length === 0 && (
            <p className="muted small">Пока пусто. Начните новый диалог.</p>
          )}
          {conversations.map((conversation) => (
            <div
              key={conversation.id}
              className={`conversation-item ${activeId === conversation.id ? 'active' : ''}`}
              onClick={() => openConversation(conversation.id)}
            >
              <div className="conversation-copy">
                <strong>{conversation.title || 'Без названия'}</strong>
                <span>{formatRelative(conversation.updatedAt)}</span>
              </div>
              <button
                className="icon-button conversation-delete"
                onClick={(event) => {
                  event.stopPropagation();
                  deleteConversation(conversation.id);
                }}
                title="Удалить"
              >
                <Trash2 size={14} />
              </button>
            </div>
          ))}
        </div>
      </aside>

      <section className="chat-main">
        <header className="chat-header">
          <div className="chat-heading">
            <Link to="/dashboard" className="chat-back">← Консоль</Link>
            <h1>{activeConversation?.title || 'Новый диалог'}</h1>
            <p className="muted">
              {activeConversation ? 'История сохраняется автоматически' : 'Выберите модель и начните диалог'}
            </p>
          </div>
          <div className="chat-controls">
            <label className="select-wrap">
              <Sparkles size={15} />
              <select value={model} onChange={(event) => setModel(event.target.value)}>
                {chatModels.map((item) => (
                  <option key={item.id} value={item.id}>
                    {item.name} {item.free ? '· free' : ''}
                  </option>
                ))}
              </select>
            </label>
            {usage && (
              <span className="pill">
                {formatTokens(usage.promptTokens + usage.completionTokens)} токенов
              </span>
            )}
          </div>
        </header>

        <div className="chat-scroll">
          {messages.length === 0 && (
            <div className="chat-welcome">
              <div className="welcome-icon"><Sparkles size={28} /></div>
              <h2>Чем помочь?</h2>
              <p className="muted">
                Задайте вопрос текстом или голосом. По умолчанию используется mock-провайдер — он работает
                без внешних ключей.
              </p>
              <div className="suggestion-grid">
                {suggestions.map((suggestion) => (
                  <button
                    key={suggestion}
                    className="suggestion"
                    onClick={() => {
                      setInput(suggestion);
                      send(suggestion);
                    }}
                  >
                    {suggestion}
                  </button>
                ))}
              </div>
            </div>
          )}

          {messages.map((message) => (
            <div key={message.id} className={`message-row message-${message.role}`}>
              <div className="message-avatar">
                {message.role === 'assistant' ? <Bot size={18} /> : <span>{message.role === 'user' ? 'Я' : 'S'}</span>}
              </div>
              <div className="message-body">
                <div className="message-meta">
                  <strong>{message.role === 'assistant' ? 'NexusAI' : message.role === 'user' ? 'Вы' : 'System'}</strong>
                  {message.pending && <span className="typing"><i /><i /><i /></span>}
                </div>
                <div className="message-content">
                  {message.role === 'assistant' ? (
                    <ReactMarkdown remarkPlugins={[remarkGfm]}>
                      {message.content || (message.pending ? '…' : '')}
                    </ReactMarkdown>
                  ) : (
                    <p>{message.content}</p>
                  )}
                </div>
                {message.role === 'assistant' && !message.pending && message.content && (
                  <div className="message-actions">
                    <button className="icon-button" onClick={() => copy(message)} title="Скопировать">
                      {copied === message.id ? <Check size={15} /> : <Copy size={15} />}
                    </button>
                    <button
                      className="icon-button"
                      onClick={() => speak(message)}
                      title="Озвучить"
                      disabled={ttsLoading === message.id}
                    >
                      {ttsLoading === message.id ? <Loader2 size={15} className="spin" /> : <Volume2 size={15} />}
                    </button>
                    {message.promptTokens !== undefined && (
                      <span className="message-usage">
                        {formatTokens(message.promptTokens + (message.completionTokens ?? 0))} токенов
                      </span>
                    )}
                  </div>
                )}
              </div>
            </div>
          ))}
          <div ref={bottomRef} />
        </div>

        <footer className="composer">
          {quotaError && (
            <div className="quota-banner">
              <div>
                <strong>Токены закончились.</strong>
                <span>{quotaError}</span>
              </div>
              <Link className="button button-primary button-small" to="/billing">
                Выбрать тариф
              </Link>
            </div>
          )}
          {recording && (
            <div className="recording-bar">
              <span className="recording-dot" />
              <span>Идёт запись · {recordSeconds}s</span>
              <button className="button button-small button-secondary" onClick={toggleRecording}>
                <VolumeX size={14} /> Остановить
              </button>
            </div>
          )}
          <div className="composer-box">
            <button
              className={`icon-button composer-mic ${recording ? 'recording' : ''}`}
              onClick={toggleRecording}
              title={recording ? 'Остановить запись' : 'Записать голос'}
            >
              <Mic size={19} />
            </button>
            <textarea
              value={input}
              onChange={(event) => setInput(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' && !event.shiftKey) {
                  event.preventDefault();
                  send();
                }
              }}
              placeholder="Спросите что угодно… (Enter — отправить, Shift+Enter — новая строка)"
              rows={1}
            />
            {streaming ? (
              <button className="button button-danger composer-send" onClick={() => abortRef.current?.abort()}>
                <Square size={16} /> Стоп
              </button>
            ) : (
              <button
                className="button button-primary composer-send"
                onClick={() => send()}
                disabled={!input.trim()}
              >
                <Send size={16} /> Отправить
              </button>
            )}
          </div>
          <div className="composer-hint">
            Модель: <code>{model}</code> · тексты промптов не пишутся в логи · голос обрабатывается отдельным сервисом
          </div>
        </footer>
      </section>
    </div>
  );
}

function toText(content: unknown): string {
  if (typeof content === 'string') return content;
  if (Array.isArray(content)) {
    return content
      .map((part) => {
        if (typeof part === 'string') return part;
        if (part && typeof part === 'object' && 'text' in part) return String((part as { text: unknown }).text);
        return '';
      })
      .join(' ')
      .trim();
  }
  if (content && typeof content === 'object') return JSON.stringify(content, null, 2);
  return '';
}
