import { useEffect, useRef, useState, type FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { Bot, Plus, Send, ListChecks, MessageCircle, ArrowRight } from 'lucide-react';
import { Link, useNavigate } from 'react-router-dom';
import * as aiApi from './aiApi';

interface Message {
  role: 'user' | 'bot';
  text: string;
  needsHelp?: boolean;
}

const COPY = {
  ru: {
    capabilities: 'Что я умею',
    support: 'Обратиться к сотруднику',
    helpTitle: 'Вот с чем я могу помочь',
    helpDescription:
      'Задайте вопрос своими словами или выберите пример. Ответы о городских услугах я уточняю по базе знаний. Для свободного разговора используется OpenAI, когда сервис доступен.',
    examples: [
      'Как подать обращение о яме на дороге?',
      'Как проверить статус обращения?',
      'Как записаться на приём?',
      'Как пользоваться картой города?',
      'Как составить текст обращения?',
    ],
    sampleTitle: 'Примеры вопросов',
    destinations: 'Полезные разделы портала',
    links: {
      submit: 'Подать обращение',
      track: 'Проверить статус',
      booking: 'Записаться на приём',
      map: 'Карта города',
    },
    supportNote:
      'Прямого онлайн-чата с сотрудником пока нет. Можно подготовить письменное обращение и отправить его самостоятельно.',
    responseHelp: 'Не нашли ответ? Выберите следующий шаг:',
    unavailable: 'Ответ сервиса недоступен. Можно посмотреть варианты помощи или написать сотрудникам.',
  },
  kk: {
    capabilities: 'Не істей аламын?',
    support: 'Қызметкерге өтініш',
    helpTitle: 'Мына сұрақтар бойынша көмектесемін',
    helpDescription:
      'Сұрағыңызды өз сөзіңізбен жазыңыз немесе мысалды таңдаңыз. Қалалық қызметтер туралы ақпаратты білім қорынан іздеймін. Еркін әңгіме үшін қолжетімді болғанда OpenAI қолданылады.',
    examples: [
      'Жолдағы шұңқыр туралы өтінішті қалай жіберемін?',
      'Өтініш мәртебесін қалай тексеремін?',
      'Қабылдауға қалай жазыламын?',
      'Қала картасын қалай қолданамын?',
      'Өтініш мәтінін қалай жазамын?',
    ],
    sampleTitle: 'Сұрақ мысалдары',
    destinations: 'Портал бөлімдері',
    links: {
      submit: 'Өтініш беру',
      track: 'Мәртебені тексеру',
      booking: 'Қабылдауға жазылу',
      map: 'Қала картасы',
    },
    supportNote:
      'Қызметкермен тікелей онлайн-чат әзірше жоқ. Жазбаша өтініш дайындап, оны өзіңіз жібере аласыз.',
    responseHelp: 'Жауап табылмады ма? Келесі әрекетті таңдаңыз:',
    unavailable: 'Сервис жауап бере алмады. Көмек нұсқаларын қараңыз немесе өтініш жіберіңіз.',
  },
  en: {
    capabilities: 'What can I ask?',
    support: 'Write to city staff',
    helpTitle: 'Here is how I can help',
    helpDescription:
      'Ask in your own words or choose a sample question. I use the knowledge base for city services and OpenAI for broader conversations when the service is available.',
    examples: [
      'How do I report a pothole?',
      'How can I check my complaint status?',
      'How do I book an appointment?',
      'How do I use the city map?',
      'Can you help me write a city request?',
    ],
    sampleTitle: 'Example questions',
    destinations: 'Useful portal pages',
    links: {
      submit: 'Submit an issue',
      track: 'Track an issue',
      booking: 'Book an appointment',
      map: 'City map',
    },
    supportNote:
      'Live chat with city staff is not connected yet. You can prepare a written request and submit it yourself.',
    responseHelp: 'Still need help? Choose a next step:',
    unavailable: 'The AI service is unavailable. Explore available help or write to city staff.',
  },
} as const;

const DESTINATIONS = [
  { key: 'submit', path: '/complaints/submit' },
  { key: 'track', path: '/complaints/track' },
  { key: 'booking', path: '/appointments/book' },
  { key: 'map', path: '/map' },
] as const;

const SESSION_STORAGE_KEY = 'ss.assistant.sessionId';
const TOKEN_STORAGE_KEY = 'ss.assistant.accessToken';

function readToken(): string | null {
  try {
    return sessionStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    return null;
  }
}
function writeToken(token: string | null) {
  try {
    if (token) sessionStorage.setItem(TOKEN_STORAGE_KEY, token);
    else sessionStorage.removeItem(TOKEN_STORAGE_KEY);
  } catch {
    // Private browsing mode may disable session storage.
  }
}
function readStoredSessionId(): string | null {
  try {
    return sessionStorage.getItem(SESSION_STORAGE_KEY);
  } catch {
    return null;
  }
}
function writeStoredSessionId(id: string | null) {
  try {
    if (id) sessionStorage.setItem(SESSION_STORAGE_KEY, id);
    else sessionStorage.removeItem(SESSION_STORAGE_KEY);
  } catch {
    // Chat still works without persistence.
  }
}

function FormattedText({ text }: { text: string }) {
  return (
    <>
      {text.split(/\n{2,}/).map((para, i) => (
        <p key={i} className="chat-paragraph">
          {para.split('\n').map((line, j) => (
            <span key={j}>
              {line}
              {j < para.split('\n').length - 1 && <br />}
            </span>
          ))}
        </p>
      ))}
    </>
  );
}

export default function AssistantPage() {
  const { t, i18n } = useTranslation();
  const navigate = useNavigate();
  const language = i18n.language.slice(0, 2) as 'ru' | 'kk' | 'en';
  const guide = COPY[language] ?? COPY.ru;
  const [messages, setMessages] = useState<Message[]>([]);
  const [input, setInput] = useState('');
  const [sessionId, setSessionId] = useState<string | null>(() => readStoredSessionId());
  const [sending, setSending] = useState(false);
  const sendingRef = useRef(false);
  const [restoring, setRestoring] = useState(false);
  const [showCapabilities, setShowCapabilities] = useState(false);
  const logRef = useRef<HTMLDivElement>(null);

  function scrollToBottom() {
    requestAnimationFrame(() => {
      logRef.current?.scrollTo({ top: logRef.current.scrollHeight, behavior: 'smooth' });
    });
  }

  useEffect(() => {
    const stored = readStoredSessionId();
    if (!stored) return;
    let cancelled = false;
    setRestoring(true);
    aiApi
      .history(stored, readToken())
      .then((rows) => {
        if (cancelled) return;
        if (rows.length === 0) {
          writeStoredSessionId(null);
          writeToken(null);
          setSessionId(null);
          return;
        }
        setMessages(
          rows.map((row) => ({
            role: row.role === 'USER' ? 'user' : 'bot',
            text: row.content,
            needsHelp: row.role === 'ASSISTANT' && row.confidence === 0,
          })),
        );
        scrollToBottom();
      })
      .catch(() => {
        // Old / inaccessible chat: start a fresh session instead of keeping a
        // stale session ID that would make every new request fail with 403.
        if (!cancelled) {
          writeStoredSessionId(null);
          writeToken(null);
          setSessionId(null);
        }
      })
      .finally(() => {
        if (!cancelled) setRestoring(false);
      });
    return () => {
      cancelled = true;
    };
  }, []);

  function startNewChat() {
    if (sendingRef.current) return;
    setMessages([]);
    setInput('');
    setSessionId(null);
    setShowCapabilities(false);
    writeStoredSessionId(null);
    writeToken(null);
  }

  async function sendMessage(raw: string) {
    const text = raw.trim();
    if (!text || sendingRef.current || restoring) return;
    sendingRef.current = true;
    setMessages((m) => [...m, { role: 'user', text }]);
    setInput('');
    setSending(true);
    setShowCapabilities(false);
    scrollToBottom();
    try {
      const response = await aiApi.chat(text, sessionId, i18n.language, readToken());
      setSessionId(response.sessionId);
      writeStoredSessionId(response.sessionId);
      if (response.accessToken) writeToken(response.accessToken);
      setMessages((m) => [
        ...m,
        {
          role: 'bot',
          text: response.answer,
          // 0 means neither a verified knowledge-base answer nor a successful model response.
          // Offer real actions instead of falsely saying a city employee was connected.
          needsHelp: response.confidence === 0,
        },
      ]);
    } catch {
      setMessages((m) => [...m, { role: 'bot', text: t('assistant.error'), needsHelp: true }]);
    } finally {
      sendingRef.current = false;
      setSending(false);
      scrollToBottom();
    }
  }

  function handleSend(event: FormEvent) {
    event.preventDefault();
    void sendMessage(input);
  }

  function toggleCapabilities() {
    setShowCapabilities((open) => !open);
    scrollToBottom();
  }

  function writeToStaff(draft = '') {
    // Route state is private to the SPA, never a query parameter; the resident
    // reviews and submits the draft explicitly on the complaint page.
    navigate('/complaints/submit', { state: { assistantDraft: draft.slice(0, 3000) } });
  }

  function latestUserBefore(index: number) {
    return (
      messages
        .slice(0, index)
        .reverse()
        .find((m) => m.role === 'user')?.text ?? ''
    );
  }

  return (
    <div className="assistant-page">
      <div className="page-header">
        <h1>{t('placeholders.aiAssistant')}</h1>
        <p>{t('assistant.subtitle')}</p>
        <p className="assistant-disclaimer">{t('assistant.disclaimer')}</p>
      </div>
      <div className="chat-shell">
        <div className="chat-toolbar">
          <div className="assistant-toolbar-actions">
            <button
              type="button"
              className="chat-newchat"
              aria-expanded={showCapabilities}
              aria-controls="assistant-capabilities"
              onClick={toggleCapabilities}
            >
              <ListChecks size={15} />
              {guide.capabilities}
            </button>
            <button type="button" className="chat-newchat" onClick={() => writeToStaff()}>
              <MessageCircle size={15} />
              {guide.support}
            </button>
          </div>
          <button
            type="button"
            className="chat-newchat"
            onClick={startNewChat}
            disabled={sending || (messages.length === 0 && !sessionId)}
          >
            <Plus size={14} />
            {t('assistant.newChat')}
          </button>
        </div>

        {showCapabilities && (
          <section
            className="assistant-capabilities-panel"
            id="assistant-capabilities"
            aria-label={guide.helpTitle}
          >
            <strong>{guide.helpTitle}</strong>
            <p>{guide.helpDescription}</p>
            <strong>{guide.sampleTitle}</strong>
            <div className="assistant-example-list">
              {guide.examples.map((question) => (
                <button
                  key={question}
                  type="button"
                  disabled={sending || restoring}
                  onClick={() => void sendMessage(question)}
                >
                  {question} <ArrowRight size={14} />
                </button>
              ))}
            </div>
            <strong>{guide.destinations}</strong>
            <div className="assistant-route-links">
              {DESTINATIONS.map((route) => (
                <Link key={route.key} to={route.path}>
                  {guide.links[route.key]}
                </Link>
              ))}
            </div>
            <p className="assistant-support-note">{guide.supportNote}</p>
          </section>
        )}

        <div className="chat-log" ref={logRef} aria-live="polite">
          {messages.length === 0 && !restoring && (
            <div className="empty-state">
              <Bot size={32} strokeWidth={1.5} className="empty-icon" />
              {t('assistant.empty')}
              <div className="chat-suggestions">
                {guide.examples.slice(0, 3).map((question) => (
                  <button
                    key={question}
                    type="button"
                    disabled={sending}
                    onClick={() => void sendMessage(question)}
                  >
                    {question}
                  </button>
                ))}
              </div>
            </div>
          )}
          {restoring && messages.length === 0 && (
            <div className="empty-state">{t('assistant.restoring')}</div>
          )}
          {messages.map((m, idx) => (
            <div
              key={idx}
              className={`chat-bubble ${m.role === 'user' ? 'chat-bubble-user' : 'chat-bubble-bot'}`}
            >
              {m.role === 'bot' ? <FormattedText text={m.text} /> : m.text}
              {m.role === 'bot' && m.needsHelp && (
                <div className="assistant-response-help">
                  <span>{guide.responseHelp}</span>
                  <div className="assistant-response-actions">
                    <button
                      type="button"
                      onClick={() => {
                        setShowCapabilities(true);
                        scrollToBottom();
                      }}
                    >
                      <ListChecks size={14} /> {guide.capabilities}
                    </button>
                    <button type="button" onClick={() => writeToStaff(latestUserBefore(idx))}>
                      <MessageCircle size={14} /> {guide.support}
                    </button>
                  </div>
                </div>
              )}
            </div>
          ))}
          {sending && (
            <div className="chat-bubble chat-bubble-bot chat-typing" aria-label={t('assistant.typing')}>
              <span className="chat-typing-dot" />
              <span className="chat-typing-dot" />
              <span className="chat-typing-dot" />
            </div>
          )}
        </div>
        <form className="chat-form" onSubmit={handleSend}>
          <input
            value={input}
            maxLength={4000}
            onChange={(event) => setInput(event.target.value)}
            placeholder={t('assistant.inputPlaceholder')}
            aria-label={t('assistant.inputPlaceholder')}
          />
          <button type="submit" disabled={sending || restoring} aria-label={t('assistant.send')}>
            {sending ? <span className="spinner" aria-hidden="true" /> : <Send size={16} />}
          </button>
        </form>
      </div>
    </div>
  );
}
