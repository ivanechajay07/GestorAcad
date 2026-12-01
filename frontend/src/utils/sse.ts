export interface SseEvent {
  event: string;
  data: string;
}

/**
 * Separa los eventos completos de un buffer SSE, conservando el fragmento
 * pendiente para la siguiente lectura del stream.
 */
export const parseSseBuffer = (buffer: string): { events: SseEvent[]; rest: string } => {
  const normalized = buffer.replace(/\r\n/g, '\n');
  const parts = normalized.split('\n\n');
  const rest = parts.pop() ?? '';
  const events: SseEvent[] = [];

  for (const part of parts) {
    if (!part.trim()) continue;
    let event = 'message';
    const data: string[] = [];
    for (const line of part.split('\n')) {
      if (line.startsWith(':')) continue;
      if (line.startsWith('event:')) {
        event = line.slice(6).trim();
      } else if (line.startsWith('data:')) {
        data.push(line.slice(5).trimStart());
      }
    }
    if (data.length > 0) {
      events.push({ event, data: data.join('\n') });
    } else {
      const raw = part.trim();
      if (raw.startsWith('{') || raw.startsWith('[')) {
        events.push({ event: 'message', data: raw });
      }
    }
  }

  return { events, rest };
};
