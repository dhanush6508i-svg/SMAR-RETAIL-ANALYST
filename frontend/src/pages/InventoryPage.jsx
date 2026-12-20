import React, { useEffect, useState } from 'react';
import { api } from '../services/api';
import AlertBanner from '../components/AlertBanner';

export default function InventoryPage() {
  const [overview, setOverview] = useState(null);
  const [logs, setLogs] = useState([]);
  const [editing, setEditing] = useState(null);
  const [stockVal, setStockVal] = useState(0);
  const [reorderVal, setReorderVal] = useState(10);
  const [note, setNote] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const load = async () => {
    try {
      const [ov, tx] = await Promise.all([
        api.getInventoryOverview(),
        api.getInventoryTransactions(),
      ]);
      setOverview(ov);
      setLogs(tx);
    } catch (e) {
      setError(e.message);
    }
  };

  useEffect(() => { load(); }, []);

  const handleAdjust = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await api.adjustInventory(editing.productId, {
        stockQuantity: Number(stockVal),
        reorderLevel: Number(reorderVal),
        referenceNote: note,
      });
      setSuccess(`Updated stock for ${editing.productName}.`);
      setEditing(null);
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  if (!overview) return <div className="card">Loading inventory...</div>;

  return (
    <div>
      <AlertBanner type="error" message={error} onClose={() => setError('')} />
      <AlertBanner type="success" message={success} onClose={() => setSuccess('')} />

      <div className="kpi-grid">
        <div className="card kpi-card"><span className="kpi-label">Total SKUs</span><span className="kpi-value">{overview.totalSkus}</span></div>
        <div className="card kpi-card"><span className="kpi-label">Total Units</span><span className="kpi-value">{overview.totalUnits}</span></div>
        <div className="card kpi-card"><span className="kpi-label">Healthy</span><span className="kpi-value" style={{ color: 'var(--success)' }}>{overview.healthyCount}</span></div>
        <div className="card kpi-card"><span className="kpi-label">Low Stock</span><span className="kpi-value" style={{ color: 'var(--warning)' }}>{overview.lowStockCount}</span></div>
        <div className="card kpi-card"><span className="kpi-label">Out of Stock</span><span className="kpi-value" style={{ color: 'var(--danger)' }}>{overview.outOfStockCount}</span></div>
      </div>

      <div className="card">
        <div className="card-title">Stock Levels & Reorder Management</div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>SKU</th><th>Product</th><th>Category</th><th>Available Stock</th><th>Reorder Level</th><th>Status</th><th>Action</th></tr>
            </thead>
            <tbody>
              {overview.products.map((p) => {
                const st = p.stockQuantity === 0 ? 'OUT' : p.stockQuantity <= p.reorderLevel ? 'LOW' : 'OK';
                return (
                  <tr key={p.productId}>
                    <td><strong>{p.sku}</strong></td>
                    <td>{p.productName}</td>
                    <td>{p.category}</td>
                    <td>{p.stockQuantity}</td>
                    <td>{p.reorderLevel}</td>
                    <td>
                      <span className={`badge ${st === 'OK' ? 'badge-success' : st === 'LOW' ? 'badge-warning' : 'badge-danger'}`}>
                        {st === 'OK' ? 'Healthy' : st === 'LOW' ? 'Low Stock' : 'Out of Stock'}
                      </span>
                    </td>
                    <td>
                      <button className="btn btn-sm btn-secondary" onClick={() => {
                        setEditing(p);
                        setStockVal(p.stockQuantity);
                        setReorderVal(p.reorderLevel);
                        setNote('');
                      }}>Adjust Stock</button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <div className="card-title">Inventory Audit Trail (Recent 100 Events)</div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Time</th><th>SKU</th><th>Product</th><th>Type</th><th>Change</th><th>Prev → New</th><th>Note</th></tr>
            </thead>
            <tbody>
              {logs.map((l) => (
                <tr key={l.inventoryTxId}>
                  <td>{new Date(l.recordedAt).toLocaleString()}</td>
                  <td>{l.sku}</td>
                  <td>{l.productName}</td>
                  <td><span className="badge badge-info">{l.changeType}</span></td>
                  <td style={{ color: l.quantityChange >= 0 ? 'var(--success)' : 'var(--danger)', fontWeight: 600 }}>
                    {l.quantityChange >= 0 ? `+${l.quantityChange}` : l.quantityChange}
                  </td>
                  <td>{l.previousStock} → {l.newStock}</td>
                  <td>{l.referenceNote || '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      {editing && (
        <div className="modal-backdrop">
          <div className="modal">
            <h2 style={{ marginBottom: 14 }}>Adjust Stock — {editing.productName}</h2>
            <form onSubmit={handleAdjust}>
              <div className="form-grid">
                <div className="form-group">
                  <label htmlFor="adjStock">New Stock Quantity</label>
                  <input id="adjStock" type="number" min="0" required value={stockVal} onChange={(e) => setStockVal(e.target.value)} />
                </div>
                <div className="form-group">
                  <label htmlFor="adjReorder">Reorder Level</label>
                  <input id="adjReorder" type="number" min="0" required value={reorderVal} onChange={(e) => setReorderVal(e.target.value)} />
                </div>
                <div className="form-group" style={{ gridColumn: '1 / -1' }}>
                  <label htmlFor="adjNote">Reference Note</label>
                  <input id="adjNote" placeholder="e.g., Supplier restock invoice #104" value={note} onChange={(e) => setNote(e.target.value)} />
                </div>
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 18 }}>
                <button type="button" className="btn btn-secondary" onClick={() => setEditing(null)}>Cancel</button>
                <button type="submit" className="btn btn-primary">Save Stock Update</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
