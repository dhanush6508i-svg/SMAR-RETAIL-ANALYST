import React, { useEffect, useState } from 'react';
import {
  ResponsiveContainer, LineChart, Line, XAxis, YAxis, Tooltip, CartesianGrid, Legend
} from 'recharts';
import { api } from '../services/api';
import AlertBanner from '../components/AlertBanner';
import EmptyState from '../components/EmptyState';

export default function ForecastingPage() {
  const [products, setProducts] = useState([]);
  const [productId, setProductId] = useState('');
  const [days, setDays] = useState(14);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    api.getProducts().then((list) => {
      setProducts(list);
      if (list.length > 0) setProductId(String(list[0].productId));
    }).catch((e) => setError(e.message));
  }, []);

  const runForecast = async () => {
    if (!productId) return;
    setLoading(true);
    setError('');
    try {
      const res = await api.getForecast(productId, days);
      setResult(res);
    } catch (e) {
      setError(e.message);
      setResult(null);
    } finally {
      setLoading(false);
    }
  };

  const chartData = result ? [
    ...(result.historical_series || []).map((pt) => ({ date: pt.date, actual: pt.quantity, predicted: null })),
    ...(result.forecast_series || []).map((pt) => ({ date: pt.date, actual: null, predicted: pt.predicted_quantity })),
  ] : [];

  return (
    <div>
      <AlertBanner type="error" message={error} onClose={() => setError('')} />

      <div className="card">
        <div className="card-title">ML Demand Forecasting (Python FastAPI + Scikit-learn)</div>
        <div className="toolbar" style={{ marginBottom: 0 }}>
          <select value={productId} onChange={(e) => setProductId(e.target.value)} style={{ minWidth: 260 }}>
            <option value="">Select Product</option>
            {products.map((p) => (
              <option key={p.productId} value={p.productId}>{p.sku} — {p.productName} (Stock: {p.stockQuantity})</option>
            ))}
          </select>
          <select value={days} onChange={(e) => setDays(Number(e.target.value))}>
            <option value={7}>Next 7 Days</option>
            <option value={14}>Next 14 Days</option>
            <option value={30}>Next 30 Days</option>
          </select>
          <button className="btn btn-primary" disabled={!productId || loading} onClick={runForecast}>
            {loading ? 'Running Model...' : 'Generate Forecast'}
          </button>
        </div>
      </div>

      {!result && !loading && (
        <div className="card">
          <EmptyState
            title="Select a product and forecast horizon"
            description="Historical sales from PostgreSQL are sent to the FastAPI Random Forest forecasting service."
          />
        </div>
      )}

      {result && (
        <div>
          {result.warning && <AlertBanner type="warning" message={result.warning} />}

          <div className="kpi-grid">
            <div className="card kpi-card">
              <span className="kpi-label">Method Used</span>
              <span style={{ fontWeight: 700, fontSize: '0.98rem' }}>{result.method_used}</span>
            </div>
            <div className="card kpi-card">
              <span className="kpi-label">Predicted Demand ({result.forecast_days}d)</span>
              <span className="kpi-value">{result.recommendation?.total_predicted_demand}</span>
            </div>
            <div className="card kpi-card">
              <span className="kpi-label">Current Stock</span>
              <span className="kpi-value">{result.recommendation?.current_stock}</span>
            </div>
            <div className="card kpi-card">
              <span className="kpi-label">Recommended Reorder</span>
              <span className="kpi-value" style={{ color: result.recommendation?.needs_restock ? 'var(--danger)' : 'var(--success)' }}>
                {result.recommendation?.recommended_reorder_quantity} units
              </span>
            </div>
          </div>

          <div className="card">
            <div className="card-title">Inventory Recommendation</div>
            <p>
              <span className={`badge ${result.recommendation?.needs_restock ? 'badge-danger' : 'badge-success'}`} style={{ marginRight: 10 }}>
                {result.recommendation?.status}
              </span>
              {result.recommendation?.message}
            </p>
          </div>

          {chartData.length > 0 && (
            <div className="card">
              <div className="card-title">Historical Sales vs Predicted Demand</div>
              <ResponsiveContainer width="100%" height={300}>
                <LineChart data={chartData}>
                  <CartesianGrid strokeDasharray="3 3" />
                  <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                  <YAxis tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Legend />
                  <Line type="monotone" dataKey="actual" name="Historical Sales" stroke="#2563eb" strokeWidth={2} dot={false} />
                  <Line type="monotone" dataKey="predicted" name="Forecasted Demand" stroke="#ea580c" strokeWidth={2} strokeDasharray="5 5" dot={false} />
                </LineChart>
              </ResponsiveContainer>
            </div>
          )}

          <div className="card">
            <div className="card-title">Model Evaluation Metrics</div>
            <p style={{ color: 'var(--muted)', marginBottom: 12 }}>{result.metrics?.note}</p>
            <div className="kpi-grid" style={{ marginBottom: 0 }}>
              <div className="kpi-card"><span className="kpi-label">MAE</span><strong>{result.metrics?.mae ?? 'N/A'}</strong></div>
              <div className="kpi-card"><span className="kpi-label">RMSE</span><strong>{result.metrics?.rmse ?? 'N/A'}</strong></div>
              <div className="kpi-card"><span className="kpi-label">MAPE (%)</span><strong>{result.metrics?.mape != null ? `${result.metrics.mape}%` : 'N/A'}</strong></div>
              <div className="kpi-card"><span className="kpi-label">Holdout Test Days</span><strong>{result.metrics?.test_days}</strong></div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
