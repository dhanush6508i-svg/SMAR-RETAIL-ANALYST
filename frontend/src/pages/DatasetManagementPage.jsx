import React, { useEffect, useState } from 'react';
import { Upload, Download, Eye, CheckCircle } from 'lucide-react';
import { api } from '../services/api';
import AlertBanner from '../components/AlertBanner';

const DATASET_TYPES = [
  { key: 'PRODUCTS', label: 'Product Dataset', cols: 'sku, product_name, category, price, stock_quantity, reorder_level' },
  { key: 'CUSTOMERS', label: 'Customer Dataset', cols: 'customer_code, customer_name, email, phone, city' },
  { key: 'SALES', label: 'Sales Dataset', cols: 'transaction_id, product_sku, customer_code, quantity, sale_date, unit_price' },
  { key: 'INVENTORY', label: 'Inventory Dataset', cols: 'product_sku, available_stock, reorder_level, inventory_update_date' },
  { key: 'WORKBOOK', label: 'Complete Excel Workbook (Multi-Sheet)', cols: 'Sheets named: Products, Customers, Sales, Inventory' },
];

export default function DatasetManagementPage() {
  const [selectedType, setSelectedType] = useState('PRODUCTS');
  const [file, setFile] = useState(null);
  const [preview, setPreview] = useState(null);
  const [importResult, setImportResult] = useState(null);
  const [history, setHistory] = useState([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadHistory = () => {
    api.getImportHistory().then(setHistory).catch(() => {});
  };

  useEffect(() => { loadHistory(); }, []);

  const currentMeta = DATASET_TYPES.find((d) => d.key === selectedType);

  const handlePreview = async () => {
    if (!file) return;
    setBusy(true);
    setError('');
    setSuccess('');
    setImportResult(null);
    try {
      const res = await api.previewDataset(selectedType, file);
      setPreview(res);
    } catch (e) {
      setError(e.message);
      setPreview(null);
    } finally {
      setBusy(false);
    }
  };

  const handleImport = async () => {
    if (!file) return;
    setBusy(true);
    setError('');
    setSuccess('');
    try {
      const res = await api.importDataset(selectedType, file);
      setImportResult(res);
      setSuccess(`Import finished: ${res.successCount} imported, ${res.skippedCount} skipped, ${res.failedCount} failed.`);
      loadHistory();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <AlertBanner type="error" message={error} onClose={() => setError('')} />
      <AlertBanner type="success" message={success} onClose={() => setSuccess('')} />

      <div className="card">
        <div className="card-title">Bulk Dataset Upload (CSV, XLSX, XLS)</div>
        <div className="tabs">
          {DATASET_TYPES.map((t) => (
            <button
              key={t.key}
              className={`tab-btn ${selectedType === t.key ? 'active' : ''}`}
              onClick={() => { setSelectedType(t.key); setPreview(null); setImportResult(null); }}
            >
              {t.label}
            </button>
          ))}
        </div>

        <p style={{ fontSize: '0.88rem', color: 'var(--muted)', marginBottom: 14 }}>
          <strong>Expected format:</strong> {currentMeta.cols}
        </p>

        <div className="toolbar">
          <input
            type="file"
            accept={selectedType === 'WORKBOOK' ? '.xlsx,.xls' : '.csv,.xlsx,.xls'}
            onChange={(e) => { setFile(e.target.files?.[0] || null); setPreview(null); setImportResult(null); }}
          />
          <button className="btn btn-secondary" disabled={!file || busy} onClick={handlePreview}>
            <Eye size={16} /> Preview & Validate
          </button>
          <button className="btn btn-primary" disabled={!file || busy} onClick={handleImport}>
            <Upload size={16} /> {busy ? 'Processing...' : 'Import Valid Records'}
          </button>
        </div>

        <div style={{ display: 'flex', gap: 10, flexWrap: 'wrap', marginTop: 8 }}>
          {selectedType !== 'WORKBOOK' && (
            <a className="btn btn-sm btn-secondary" href={api.getTemplateUrl(selectedType, 'csv')}>
              <Download size={14} /> Download CSV Template
            </a>
          )}
          <a className="btn btn-sm btn-secondary" href={api.getTemplateUrl(selectedType, 'xlsx')}>
            <Download size={14} /> Download Excel (.xlsx) Template
          </a>
        </div>
      </div>

      {preview && (
        <div className="card">
          <div className="card-title">Validation Preview — {preview.fileName}</div>
          <div className="kpi-grid">
            <div className="kpi-card"><span className="kpi-label">Total Rows</span><strong>{preview.totalRows}</strong></div>
            <div className="kpi-card"><span className="kpi-label">Valid New Rows</span><strong style={{ color: 'var(--success)' }}>{preview.validRows}</strong></div>
            <div className="kpi-card"><span className="kpi-label">Duplicates (Will Skip)</span><strong style={{ color: 'var(--warning)' }}>{preview.duplicateRows}</strong></div>
            <div className="kpi-card"><span className="kpi-label">Invalid Rows</span><strong style={{ color: 'var(--danger)' }}>{preview.invalidRows}</strong></div>
          </div>

          {preview.previewRows?.length > 0 && (
            <div className="table-wrap" style={{ marginBottom: 16 }}>
              <table>
                <thead>
                  <tr>{preview.columns.map((c) => <th key={c}>{c}</th>)}</tr>
                </thead>
                <tbody>
                  {preview.previewRows.map((row, idx) => (
                    <tr key={idx}>{preview.columns.map((c) => <td key={c}>{row[c]}</td>)}</tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}

          {preview.rowErrors?.length > 0 && (
            <div>
              <h4 style={{ color: 'var(--danger)', marginBottom: 8 }}>Row-Level Validation Errors</h4>
              <div className="table-wrap">
                <table>
                  <thead><tr><th>Sheet</th><th>Row #</th><th>Error</th></tr></thead>
                  <tbody>
                    {preview.rowErrors.slice(0, 25).map((e, i) => (
                      <tr key={i}><td>{e.sheetName || selectedType}</td><td>{e.rowNumber}</td><td>{e.message}</td></tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {importResult && (
        <div className="card">
          <div className="card-title"><span style={{ display: 'flex', alignItems: 'center', gap: 6 }}><CheckCircle size={18} color="var(--success)" /> Import Summary</span></div>
          <div className="kpi-grid" style={{ marginBottom: 0 }}>
            <div className="kpi-card"><span className="kpi-label">Total Rows</span><strong>{importResult.totalRows}</strong></div>
            <div className="kpi-card"><span className="kpi-label">Imported</span><strong style={{ color: 'var(--success)' }}>{importResult.successCount}</strong></div>
            <div className="kpi-card"><span className="kpi-label">Skipped (Duplicates)</span><strong style={{ color: 'var(--warning)' }}>{importResult.skippedCount}</strong></div>
            <div className="kpi-card"><span className="kpi-label">Failed</span><strong style={{ color: 'var(--danger)' }}>{importResult.failedCount}</strong></div>
          </div>
        </div>
      )}

      <div className="card">
        <div className="card-title">Dataset Import History</div>
        {history.length === 0 ? (
          <p style={{ color: 'var(--muted)' }}>No imports recorded yet.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Date</th><th>Type</th><th>File</th><th>Total</th><th>Imported</th><th>Skipped</th><th>Failed</th><th>Status</th></tr>
              </thead>
              <tbody>
                {history.map((h) => (
                  <tr key={h.importId}>
                    <td>{new Date(h.importedAt).toLocaleString()}</td>
                    <td>{h.datasetType}</td>
                    <td>{h.fileName}</td>
                    <td>{h.totalRows}</td>
                    <td>{h.successCount}</td>
                    <td>{h.skippedCount}</td>
                    <td>{h.failedCount}</td>
                    <td>
                      <span className={`badge ${h.status === 'COMPLETED' ? 'badge-success' : h.status === 'PARTIAL' ? 'badge-warning' : 'badge-danger'}`}>
                        {h.status}
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>
    </div>
  );
}
