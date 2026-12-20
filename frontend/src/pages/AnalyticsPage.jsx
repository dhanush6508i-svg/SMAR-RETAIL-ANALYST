import React, { useEffect, useState } from 'react';
import {
  ResponsiveContainer, BarChart, Bar, LineChart, Line, XAxis, YAxis, Tooltip, CartesianGrid
} from 'recharts';
import { api, formatINR } from '../services/api';
import AlertBanner from '../components/AlertBanner';
import EmptyState from '../components/EmptyState';

export default function AnalyticsPage() {
  const [data, setData] = useState(null);
  const [startDate, setStartDate] = useState('');
  const [endDate, setEndDate] = useState('');
  const [granularity, setGranularity] = useState('daily');
  const [error, setError] = useState('');

  const load = async () => {
    setError('');
    try {
      const res = await api.getAnalytics(startDate, endDate);
      setData(res);
    } catch (e) {
      setError(e.message);
    }
  };

  useEffect(() => { load(); }, [startDate, endDate]);

  if (error) return <AlertBanner type="error" message={error} />;
  if (!data) return <div className="card">Loading analytics...</div>;

  if (!data.hasData) {
    return (
      <div className="card">
        <EmptyState
          title="No analytics data available"
          description="Record sales or import a historical Sales CSV/Excel dataset to unlock daily, weekly, monthly, product, and customer analytics."
        />
      </div>
    );
  }

  const trendSeries = granularity === 'weekly' ? data.weeklySales : granularity === 'monthly' ? data.monthlySales : data.dailySales;

  return (
    <div>
      <div className="card">
        <div className="toolbar" style={{ marginBottom: 0 }}>
          <label>Date Filter:</label>
          <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} />
          <span>to</span>
          <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} />
          <button className="btn btn-secondary btn-sm" onClick={() => { setStartDate(''); setEndDate(''); }}>Reset</button>
          <div style={{ marginLeft: 'auto', display: 'flex', gap: 6 }}>
            {['daily', 'weekly', 'monthly'].map((g) => (
              <button key={g} className={`tab-btn ${granularity === g ? 'active' : ''}`} onClick={() => setGranularity(g)}>
                {g.charAt(0).toUpperCase() + g.slice(1)}
              </button>
            ))}
          </div>
        </div>
      </div>

      <div className="kpi-grid">
        <div className="card kpi-card"><span className="kpi-label">Filtered Revenue</span><span className="kpi-value">{formatINR(data.totalRevenue)}</span></div>
        <div className="card kpi-card"><span className="kpi-label">Transactions</span><span className="kpi-value">{data.totalTransactions}</span></div>
        <div className="card kpi-card"><span className="kpi-label">Units Sold</span><span className="kpi-value">{data.totalUnitsSold}</span></div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-title">{granularity.toUpperCase()} Sales Revenue</div>
          <ResponsiveContainer width="100%" height={260}>
            <LineChart data={trendSeries}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="period" tick={{ fontSize: 11 }} />
              <YAxis tick={{ fontSize: 11 }} />
              <Tooltip formatter={(v) => formatINR(v)} />
              <Line type="monotone" dataKey="revenue" stroke="#2563eb" strokeWidth={2} />
            </LineChart>
          </ResponsiveContainer>
        </div>

        <div className="card">
          <div className="card-title">Category-Wise Revenue</div>
          <ResponsiveContainer width="100%" height={260}>
            <BarChart data={data.categoryRevenue}>
              <CartesianGrid strokeDasharray="3 3" />
              <XAxis dataKey="category" tick={{ fontSize: 11 }} />
              <YAxis tick={{ fontSize: 11 }} />
              <Tooltip formatter={(v) => formatINR(v)} />
              <Bar dataKey="revenue" fill="#10b981" radius={[4, 4, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-title">Best-Selling Products</div>
          <div className="table-wrap">
            <table>
              <thead><tr><th>SKU</th><th>Product</th><th>Units Sold</th><th>Revenue</th></tr></thead>
              <tbody>
                {data.bestSellingProducts.map((p) => (
                  <tr key={p.productId}>
                    <td>{p.sku}</td><td>{p.productName}</td><td>{p.unitsSold}</td><td>{formatINR(p.revenue)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>

        <div className="card">
          <div className="card-title">Least-Selling Products</div>
          <div className="table-wrap">
            <table>
              <thead><tr><th>SKU</th><th>Product</th><th>Units Sold</th><th>Revenue</th></tr></thead>
              <tbody>
                {data.leastSellingProducts.map((p) => (
                  <tr key={p.productId}>
                    <td>{p.sku}</td><td>{p.productName}</td><td>{p.unitsSold}</td><td>{formatINR(p.revenue)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>

      <div className="card">
        <div className="card-title">Top Customer Purchase Analysis</div>
        {data.customerAnalysis.length === 0 ? (
          <EmptyState title="No linked customer purchases" description="Link customers to sales to view purchase rankings." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Code</th><th>Customer</th><th>City</th><th>Orders</th><th>Units</th><th>Total Spent</th></tr></thead>
              <tbody>
                {data.customerAnalysis.map((c) => (
                  <tr key={c.customerId}>
                    <td>{c.customerCode}</td><td>{c.customerName}</td><td>{c.city || '—'}</td>
                    <td>{c.transactions}</td><td>{c.totalUnits}</td><td><strong>{formatINR(c.totalSpent)}</strong></td>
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
