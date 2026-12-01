import api from './api';

export type PortalFileKind = 'materials' | 'submissions' | 'justifications' | 'messages';

const filenameFrom = (disposition?: string, fallback = 'adjunto'): string => {
  if (!disposition) return fallback;
  const encoded = /filename\*=UTF-8''([^;]+)/i.exec(disposition);
  if (encoded?.[1]) {
    try {
      return decodeURIComponent(encoded[1]);
    } catch {
      return fallback;
    }
  }
  const plain = /filename="?([^";]+)"?/i.exec(disposition);
  return plain?.[1]?.trim() || fallback;
};

const saveBlob = (blob: Blob, filename: string): void => {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.rel = 'noopener';
  document.body.appendChild(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1500);
};

export const fileService = {
  async downloadAttachment(
    kind: PortalFileKind,
    id: number,
    fallbackName = 'adjunto'
  ): Promise<string> {
    const response = await api.get<Blob>(`/v1/files/${kind}/${id}`, {
      responseType: 'blob',
      headers: { Accept: '*/*' },
    });
    const filename = filenameFrom(response.headers['content-disposition'], fallbackName);
    saveBlob(response.data, filename);
    return filename;
  },
};
