import React from 'react';
import { ChevronLeft, ChevronRight } from 'lucide-react';

interface PaginationProps {
  page: number;
  pageSize: number;
  total: number;
  onChange: (page: number) => void;
  itemLabel?: string;
  pageSizeOptions?: number[];
  onPageSizeChange?: (pageSize: number) => void;
}

export const Pagination: React.FC<PaginationProps> = ({
  page,
  pageSize,
  total,
  onChange,
  itemLabel = 'registros',
  pageSizeOptions = [8, 15, 25, 50],
  onPageSizeChange,
}) => {
  const totalPages = Math.max(1, Math.ceil(total / pageSize));
  if (total === 0) return null;

  const from = (page - 1) * pageSize + 1;
  const to = Math.min(page * pageSize, total);

  const buildPages = (): (number | '...')[] => {
    if (totalPages <= 7) {
      return Array.from({ length: totalPages }, (_, i) => i + 1);
    }
    const pages: (number | '...')[] = [1];
    if (page > 3) pages.push('...');
    for (let p = Math.max(2, page - 1); p <= Math.min(totalPages - 1, page + 1); p++) {
      pages.push(p);
    }
    if (page < totalPages - 2) pages.push('...');
    pages.push(totalPages);
    return pages;
  };

  return (
    <div className="pagination">
      <div className="pagination__summary">
        <span>
          Mostrando <strong>{from}–{to}</strong> de <strong>{total}</strong> {itemLabel}
        </span>
        {onPageSizeChange && (
          <label className="pagination__size">
            <span>Por página</span>
            <select
              aria-label="Registros por página"
              value={pageSize}
              onChange={(event) => {
                onPageSizeChange(Number(event.target.value));
                onChange(1);
              }}
            >
              {(pageSizeOptions.includes(pageSize)
                ? pageSizeOptions
                : [pageSize, ...pageSizeOptions].sort((a, b) => a - b)
              ).map((sizeOption) => (
                <option key={sizeOption} value={sizeOption}>
                  {sizeOption}
                </option>
              ))}
            </select>
          </label>
        )}
      </div>

      <nav className="pagination__pages" aria-label="Paginación">
        <button
          type="button"
          className="pagination__nav"
          aria-label="Página anterior"
          disabled={page <= 1}
          onClick={() => onChange(page - 1)}
        >
          <ChevronLeft size={16} />
        </button>

        {buildPages().map((p, index) =>
          p === '...' ? (
            <span key={`gap-${index}`} className="pagination__ellipsis" aria-hidden="true">
              …
            </span>
          ) : (
            <button
              key={p}
              type="button"
              className={`pagination__page${p === page ? ' is-active' : ''}`}
              aria-current={p === page ? 'page' : undefined}
              onClick={() => onChange(p)}
            >
              {p}
            </button>
          )
        )}

        <button
          type="button"
          className="pagination__nav"
          aria-label="Página siguiente"
          disabled={page >= totalPages}
          onClick={() => onChange(page + 1)}
        >
          <ChevronRight size={16} />
        </button>
      </nav>
    </div>
  );
};
