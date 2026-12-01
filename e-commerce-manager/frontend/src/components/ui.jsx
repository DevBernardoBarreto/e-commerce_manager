import React from 'react';

export function Alert({ kind = 'error', children, onClose }) {
  if (!children) return null;
  return (
    <div className={`alert ${kind}`} role="alert">
      <span>{children}</span>
      {onClose && (
        <button className="link" onClick={onClose} aria-label="Fechar">
          ×
        </button>
      )}
    </div>
  );
}

export function Modal({ title, onClose, children }) {
  return (
    <div className="overlay" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()} role="dialog" aria-label={title}>
        <div className="modal-head">
          <h3>{title}</h3>
          <button className="link" onClick={onClose} aria-label="Fechar">
            ×
          </button>
        </div>
        {children}
      </div>
    </div>
  );
}

const LABELS = {
  PENDING: 'Pendente',
  CONFIRMED: 'Confirmado',
  SHIPPED: 'Enviado',
  DELIVERED: 'Entregue',
  CANCELLED: 'Cancelado',
  FAILED: 'Falhou',
  ENTRY: 'Entrada',
  EXIT: 'Saída',
  RESERVATION: 'Reserva',
  RELEASE: 'Liberação',
};

export const label = (v) => LABELS[v] || v;

export function Badge({ value }) {
  return <span className={`badge ${String(value).toLowerCase()}`}>{label(value)}</span>;
}

export function Stat({ title, value, tone }) {
  return (
    <div className={`card stat ${tone || ''}`}>
      <div className="stat-title">{title}</div>
      <div className="stat-value">{value}</div>
    </div>
  );
}
