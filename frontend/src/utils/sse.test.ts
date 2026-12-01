import { describe, expect, it } from 'vitest';
import { parseSseBuffer } from './sse';

describe('parseSseBuffer', () => {
  it('separa eventos completos y conserva el fragmento pendiente', () => {
    const result = parseSseBuffer(
      'event: connected\ndata: ok\n\n' +
      'event: message\ndata: {"id":1}\n\n' +
      'event: message\ndata: {"id":2}'
    );

    expect(result.events).toEqual([
      { event: 'connected', data: 'ok' },
      { event: 'message', data: '{"id":1}' },
    ]);
    expect(result.rest).toBe('event: message\ndata: {"id":2}');
  });

  it('admite saltos CRLF, comentarios y data en varias líneas', () => {
    const result = parseSseBuffer(
      ': ping\r\n\r\n' +
      'event: message\r\n' +
      'data: primera línea\r\n' +
      'data: segunda línea\r\n\r\n'
    );

    expect(result.events).toEqual([
      { event: 'message', data: 'primera línea\nsegunda línea' },
    ]);
    expect(result.rest).toBe('');
  });

  it('usa message como evento por defecto y descarta bloques sin data', () => {
    const result = parseSseBuffer('data: hola\n\n: solo comentario\n\n');

    expect(result.events).toEqual([{ event: 'message', data: 'hola' }]);
    expect(result.rest).toBe('');
  });

  it('devuelve un buffer incompleto sin eventos', () => {
    const result = parseSseBuffer('event: message\ndata: {"id":');

    expect(result.events).toEqual([]);
    expect(result.rest).toBe('event: message\ndata: {"id":');
  });

  it('interpreta frames JSON sin prefijo data como mensajes', () => {
    const result = parseSseBuffer('{"sectionId":1,"readerRole":"ESTUDIANTE"}\n\n');

    expect(result.events).toEqual([
      { event: 'message', data: '{"sectionId":1,"readerRole":"ESTUDIANTE"}' },
    ]);
  });
});
