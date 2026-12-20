import React, { useEffect, useState } from 'react';
import { api, formatINR } from '../services/api';
import AlertBanner from '../components/AlertBanner';
import EmptyState from '../components/EmptyState';

export default function SalesPage() {
  const [sales, setSales] = useState([]);
  const [products, setProducts] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [search, setSearch] = useState('');
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [form, setForm] = useState({
    productId: '',
    customerId: '',
    quantity: 1,
    transactionDate: new Date().toISOString().slice(0, 10),
  });
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const load = async () => {
    try {
      const [sList, pList, cList] = await Promise.all([
        api.getSales({ startDate, endDate, search }),
        api.getProducts(),
        api.getCustomers(),
      ]);
      setSales(sList);
      setProducts(pList);
      setCustomers(cList);
    } catch (e) {
      setError(e.message);
    }
  };

  useEffect(() => { load(); }, [startDate, endDate, search]);

  const selectedProduct = products.find((p) => String(p.productId) === String(form.productId));
  const computedTotal = selectedProduct ? Number(selectedProduct.price) * Number(form.quantity || 0) : 0;

  const handleRecordSale = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await api.recordSale({
        productId: Number(form.productId),
        customerId: form.customerId ? Number(form.customerId) : null,
        quantity: Number(form.quantity),
        transactionDate: form.transactionDate,
      });
      setSuccess('Sale recorded and stock updated.');
      setForm({ ...form, quantity: 1 });
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div>
      <AlertBanner type="error" message={error} onClose={() => setError('')} />
      <AlertBanner type="success" message={success} onClose={() => setSuccess('')} />

      <div className="card">
        <div className="card-title">Record New Sale</div>
        <form onSubmit={handleRecordSale}>
          <div className="form-grid">
            <div className="form-group">
              <label htmlFor="sProd">Product *</label>
              <select id="sProd" required value={form.productId} onChange={(e) => setForm({ ...form, productId: e.target.value })}>
                <option value="">Select Product</option>
                {products.map((p) => (
                  <option key={p.productId} value={p.productId}>
                    {p.sku} — {p.productName} (Stock: {p.stockQuantity}, {formatINR(p.price)})
                  </option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label htmlFor="sCust">Customer (Optional)</label>
              <select id="sCust" value={form.customerId} onChange={(e) => setForm({ ...form, customerId: e.target.value })}>
                <option value="">Walk-in Customer</option>
                {customers.map((c) => (
                  <option key={c.customerId} value={c.customerId}>{c.customerCode} — {c.customerName}</option>
                ))}
              </select>
            </div>
            <div className="form-group">
              <label htmlFor="sQty">Quantity *</label>
              <input id="sQty" type="number" min="1" required value={form.quantity} onChange={(e) => setForm({ ...form, quantity: e.target.value })} />
            </div>
            <div className="form-group">
              <label htmlFor="sDate">Transaction Date *</label>
              <input id="sDate" type="date" required value={form.transactionDate} onChange={(e) => setForm({ ...form, transactionDate: e.target.value })} />
            </div>
          </div>
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', marginTop: 16 }}>
            <div>
              <strong>Calculated Total: </strong>
              <span style={{ fontSize: '1.15rem', color: 'var(--primary)' }}>{formatINR(computedTotal)}</span>
            </div>
            <button type="submit" className="btn btn-primary">Record Sale</button>
          </div>
        </form>
      </div>

      <div className="card">
        <div className="card-title">Sales History</div>
        <div className="toolbar">
          <input type="text" placeholder="Search product, SKU, customer, Tx ID..." value={search} onChange={(e) => setSearch(e.target.value)} style={{ flex: 1, minWidth: 200 }} />
          <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} aria-label="Start Date" />
          <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} aria-label="End Date" />
        </div>
        {sales.length === 0 ? (
          <EmptyState title="No sales transactions" description="Record a sale above or upload historical sales in Dataset Management." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>ID</th><th>Date</th><th>Product</th><th>Customer</th>
                  <th>Qty</th><th>Unit Price</th><th>Total</th><th>Source</th>
                </tr>
              </thead>
              <tbody>
                {sales.map((s) => (
                  <tr key={s.saleId}>
                    <td>{s.externalTransactionId || `#${s.saleId}`}</td>
                    <td>{s.transactionDate}</td>
                    <td>{s.productName} <small style={{ color: 'var(--muted)' }}>({s.productSku})</small></td>
                    <td>{s.customerName || 'Walk-in'}</td>
                    <td>{s.quantity}</td>
                    <td>{formatINR(s.unitPrice)}</td>
                    <td><strong>{formatINR(s.totalAmount)}</strong></td>
                    <td><span className={`badge ${s.source === 'MANUAL' ? 'badge-info' : 'badge-success'}`}>{s.source}</span></td>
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
