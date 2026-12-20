import React from 'react';

export default function AlertBanner({ type = 'error', message, onClose }) {
  if (!message) return null;
  const cls = type === 'success' ? 'alert-success' : type === 'warning' ? 'alert-warning' : 'alert-error';
  return (
    <div className={`alert ${cls}`} role="alert">
      <span>{message}</span>
      {onClose && (
        <button className="btn btn-sm btn-secondary" onClick={onClose} aria-label="Close notification">
          Dismiss
        </button>
      )}
    </div>
  );
}
