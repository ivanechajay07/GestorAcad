import { useEffect, useMemo, useRef, useState } from 'react';
import { MessageSquare, Paperclip, Search, Send, Users } from 'lucide-react';
import { Badge } from '../ui/Badge';
import { Button } from '../ui/Button';
import { EmptyState } from '../ui/EmptyState';
import type { ConversationMessageDto, DirectMessageDto } from '../../services/messagingService';

interface MessagesPanelProps {
  conversations: ConversationMessageDto[];
  selectedKey: string | null;
  onSelect: (conversation: ConversationMessageDto, key: string) => void;
  messages: DirectMessageDto[];
  currentRole: 'DOCENTE' | 'ESTUDIANTE';
  loadingConversations: boolean;
  loadingMessages: boolean;
  sending: boolean;
  onSend: (content: string) => Promise<boolean>;
  onSendAttachment?: (file: File, content: string) => Promise<boolean>;
  onBroadcast?: (content: string, file?: File | null) => Promise<boolean>;
  onDownloadAttachment?: (message: DirectMessageDto) => void;
  sendingAttachment?: boolean;
  broadcasting?: boolean;
}

const formatTime = (value?: string | null): string => {
  if (!value) return '';
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('es-PE', { dateStyle: 'short', timeStyle: 'short' });
};

const formatSize = (bytes?: number | null): string => {
  if (!bytes || bytes <= 0) return '';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
};

const conversationKey = (conversation: ConversationMessageDto): string =>
  `${conversation.sectionId}-${conversation.teacherId}-${conversation.studentId}`;

export const MessagesPanel = ({
  conversations,
  selectedKey,
  onSelect,
  messages,
  currentRole,
  loadingConversations,
  loadingMessages,
  sending,
  onSend,
  onSendAttachment,
  onBroadcast,
  onDownloadAttachment,
  sendingAttachment = false,
  broadcasting = false,
}: MessagesPanelProps) => {
  const [draft, setDraft] = useState('');
  const [query, setQuery] = useState('');
  const [broadcastMode, setBroadcastMode] = useState(false);
  const threadRef = useRef<HTMLDivElement>(null);
  const attachmentRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (threadRef.current) {
      threadRef.current.scrollTop = threadRef.current.scrollHeight;
    }
  }, [messages, selectedKey]);

  const selectedConversation = useMemo(
    () => conversations.find((conversation) => conversationKey(conversation) === selectedKey) ?? null,
    [conversations, selectedKey]
  );

  const filteredConversations = useMemo(() => {
    const normalize = (value: string) => value
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .toLocaleLowerCase();
    const term = normalize(query.trim());
    if (!term) return conversations;
    return conversations.filter((conversation) => {
      const title = currentRole === 'DOCENTE' ? conversation.studentName : conversation.teacherName;
      const haystack = normalize(
        `${title} ${conversation.courseCode} ${conversation.courseName} ${conversation.lastMessage ?? ''}`
      );
      return haystack.includes(term);
    });
  }, [conversations, currentRole, query]);

  const submit = async () => {
    const content = draft.trim();
    if (!content) return;
    const ok = broadcastMode && onBroadcast
      ? await onBroadcast(content, null)
      : await onSend(content);
    if (ok) setDraft('');
  };

  const sendAttachment = async (file: File) => {
    const content = draft.trim();
    const ok = broadcastMode && onBroadcast
      ? await onBroadcast(content, file)
      : onSendAttachment
        ? await onSendAttachment(file, content)
        : false;
    if (ok) {
      setDraft('');
      setBroadcastMode(false);
    }
  };

  if (loadingConversations && conversations.length === 0) {
    return <p className="student-services__empty">Cargando conversaciones...</p>;
  }

  if (conversations.length === 0) {
    return (
      <EmptyState
        compact
        icon={<MessageSquare size={22} />}
        title="Sin conversaciones"
        description={currentRole === 'DOCENTE'
          ? 'Cuando tengas estudiantes matriculados podrás iniciar una conversación.'
          : 'Cuando tus docentes te envíen un mensaje, aparecerá aquí.'}
      />
    );
  }

  return (
    <div className="messages-panel">
      <div className="messages-list" aria-label="Conversaciones">
        <div className="messages-search">
          <Search size={14} aria-hidden="true" />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Buscar conversación..."
            aria-label="Buscar conversación"
          />
        </div>
        {filteredConversations.length === 0 && (
          <p className="messages-list__empty">Sin coincidencias.</p>
        )}
        {filteredConversations.map((conversation) => {
          const key = conversationKey(conversation);
          const active = key === selectedKey;
          const title = currentRole === 'DOCENTE'
            ? conversation.studentName
            : conversation.teacherName;
          const subtitle = currentRole === 'DOCENTE'
            ? `${conversation.courseCode}-${conversation.sectionCode} · ${conversation.courseName}`
            : `${conversation.courseCode}-${conversation.sectionCode} · ${conversation.periodCode ?? ''}`;
          return (
            <button
              key={key}
              type="button"
              className={`messages-list__item${active ? ' is-active' : ''}`}
              onClick={() => onSelect(conversation, key)}
            >
              <span className="messages-list__avatar" aria-hidden="true">
                {title.slice(0, 1).toUpperCase()}
              </span>
              <span className="messages-list__copy">
                <strong>{title}</strong>
                <small>{subtitle}</small>
                <span className="messages-list__preview">
                  {conversation.lastMessage ?? 'Inicia la conversación'}
                </span>
              </span>
              <span className="messages-list__meta">
                {conversation.lastMessageAt && <time>{formatTime(conversation.lastMessageAt)}</time>}
                {conversation.unreadCount > 0 && (
                  <Badge variant="warning" size="sm">{conversation.unreadCount}</Badge>
                )}
              </span>
            </button>
          );
        })}
      </div>

      <div className="messages-thread" aria-label="Conversación seleccionada">
        {!selectedConversation ? (
          <div className="messages-thread__empty">
            <MessageSquare size={22} aria-hidden="true" />
            <strong>Selecciona una conversación</strong>
            <span>Elige un contacto de la lista para ver los mensajes.</span>
          </div>
        ) : (
          <>
            <header className="messages-thread__head">
              <div>
                <strong>
                  {currentRole === 'DOCENTE'
                    ? selectedConversation.studentName
                    : selectedConversation.teacherName}
                </strong>
                <span>
                  {selectedConversation.courseCode}-{selectedConversation.sectionCode} ·{' '}
                  {selectedConversation.courseName}
                </span>
              </div>
              <div className="messages-thread__actions">
                {onBroadcast && (
                  <button
                    type="button"
                    className={`messages-broadcast-toggle${broadcastMode ? ' is-active' : ''}`}
                    aria-pressed={broadcastMode}
                    onClick={() => setBroadcastMode((current) => !current)}
                    title="Enviar el próximo mensaje a todos los estudiantes de la sección"
                  >
                    <Users size={14} aria-hidden="true" />
                    {broadcastMode ? 'Modo grupal' : 'Toda la sección'}
                  </button>
                )}
                <Badge variant="outline" size="sm">
                  {selectedConversation.periodCode ?? 'Periodo'}
                </Badge>
              </div>
            </header>

            <div
              className="messages-thread__body"
              ref={threadRef}
              tabIndex={0}
              aria-label="Mensajes de la conversación"
            >
              {loadingMessages ? (
                <p className="student-services__empty">Cargando mensajes...</p>
              ) : messages.length === 0 ? (
                <p className="messages-thread__hint">
                  Todavía no hay mensajes. Escribe el primero para iniciar la conversación.
                </p>
              ) : (
                messages.map((message) => {
                  const own = message.senderRole === currentRole;
                  return (
                    <div className={`message-bubble${own ? ' is-own' : ' is-other'}`} key={message.id}>
                      {message.hasAttachment && message.attachmentName && (
                        onDownloadAttachment ? (
                          <button
                            type="button"
                            className="message-attachment"
                            onClick={() => onDownloadAttachment(message)}
                            title={`Descargar ${message.attachmentName}`}
                          >
                            <Paperclip size={14} aria-hidden="true" />
                            <span className="sr-only">Descargar adjunto </span>
                            <span>{message.attachmentName}</span>
                            {message.attachmentSize ? <small>{formatSize(message.attachmentSize)}</small> : null}
                          </button>
                        ) : (
                          <span className="message-attachment">
                            <Paperclip size={14} aria-hidden="true" />
                            <span>{message.attachmentName}</span>
                            {message.attachmentSize ? <small>{formatSize(message.attachmentSize)}</small> : null}
                          </span>
                        )
                      )}
                      {message.content && <p>{message.content}</p>}
                      <span>
                        {formatTime(message.createdAt)}
                        {own && <> · {message.read ? 'Leído' : 'Enviado'}</>}
                      </span>
                    </div>
                  );
                })
              )}
            </div>

            <form
              className="messages-composer"
              onSubmit={(event) => {
                event.preventDefault();
                void submit();
              }}
            >
              <input
                ref={attachmentRef}
                type="file"
                className="sr-only"
                tabIndex={-1}
                aria-hidden="true"
                accept=".pdf,.png,.jpg,.jpeg,.webp,.doc,.docx,.xls,.xlsx,.ppt,.pptx,.txt,.csv,.zip"
                onChange={(event) => {
                  const file = event.target.files?.[0];
                  event.target.value = '';
                  if (file) void sendAttachment(file);
                }}
              />
              <button
                type="button"
                className="messages-attach"
                onClick={() => attachmentRef.current?.click()}
                disabled={sending || sendingAttachment || broadcasting}
                aria-label="Adjuntar archivo"
                title="Adjuntar PDF, Office, imagen o ZIP (máx. 10 MB)"
              >
                <Paperclip size={16} aria-hidden="true" />
              </button>
              <textarea
                value={draft}
                onChange={(event) => setDraft(event.target.value)}
                placeholder={broadcastMode
                  ? 'Mensaje para todos los estudiantes de la sección...'
                  : 'Escribe un mensaje...'}
                maxLength={1000}
                rows={2}
                aria-label="Mensaje"
              />
              <Button
                type="submit"
                size="sm"
                leftIcon={<Send size={14} />}
                isLoading={broadcastMode ? broadcasting : sending}
                disabled={!draft.trim()}
              >
                {broadcastMode ? 'Enviar a la sección' : 'Enviar'}
              </Button>
            </form>
            {broadcastMode && (
              <p className="messages-composer__hint" role="status">
                <Users size={13} aria-hidden="true" /> El mensaje se enviará a todos los estudiantes de la sección.
              </p>
            )}
          </>
        )}
      </div>
    </div>
  );
};
