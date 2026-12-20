import React, { useEffect, useState } from 'react';
import {
  ResponsiveContainer, LineChart, Line, XAxis, YAxis, Tooltip, CartesianGrid,
  BarChart, Bar
} from 'recharts';
import { api, formatINR } from '../services/api';
import AlertBanner from '../components/AlertBanner';
import EmptyState from '../components/EmptyState';

export default function DashboardPage({ onNavigate }) {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    api.getDashboard()
      .then(setData)
      .catch((e) => setError(e.message))
      .finally(() => setLoading(false));
  }, []);

  if (loading) return <div className="card">Loading live dashboard metrics...</div>;
  if (error) return <AlertBanner type="error" message={error} />;
  if (!data) return null;

  return (
    <div>
      <div className="kpi-grid">
        <div className="card kpi-card">
          <span className="kpi-label">Total Revenue</span>
          <span className="kpi-value">{formatINR(data.totalRevenue)}</span>
        </div>
        <div className="card kpi-card">
          <span className="kpi-label">Sales Transactions</span>
          <span className="kpi-value">{data.totalSalesTransactions}</span>
        </div>
        <div className="card kpi-card">
          <span className="kpi-label">Total Products</span>
          <span className="kpi-value">{data.totalProducts}</span>
        </div>
        <div className="card kpi-card">
          <span className="kpi-label">Total Customers</span>
          <span className="kpi-value">{data.totalCustomers}</span>
        </div>
        <div className="card kpi-card">
          <span className="kpi-label">Total Stock Units</span>
          <span className="kpi-value">{data.totalStockQuantity}</span>
        </div>
        <div className="card kpi-card">
          <span className="kpi-label">Low-Stock Alerts</span>
          <span className="kpi-value" style={{ color: data.lowStockCount > 0 ? 'var(--danger)' : 'var(--success)' }}>
            {data.lowStockCount}
          </span>
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-title">Sales Trend (Revenue)</div>
          {data.salesTrend?.length > 0 ? (
            <ResponsiveContainer width="100%" height={260}>
              <LineChart data={data.salesTrend}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="date" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip formatter={(v) => formatINR(v)} />
                <Line type="monotone" dataKey="revenue" stroke="#2563eb" strokeWidth={2} dot={false} />
              </LineChart>
            </ResponsiveContainer>
          ) : (
            <EmptyState
              title="No sales recorded yet"
              description="Record a sale or upload a sales dataset to view trends."
              action={<button className="btn btn-primary" onClick={() => onNavigate('datasets')}>Upload Dataset</button>}
            />
          )}
        </div>

        <div className="card">
          <div className="card-title">Category-Wise Sales Revenue</div>
          {data.categorySales?.length > 0 ? (
            <ResponsiveContainer width="100%" height={260}>
              <BarChart data={data.categorySales}>
                <CartesianGrid strokeDasharray="3 3" />
                <XAxis dataKey="category" tick={{ fontSize: 11 }} />
                <YAxis tick={{ fontSize: 11 }} />
                <Tooltip formatter={(v) => formatINR(v)} />
                <Bar dataKey="revenue" fill="#0ea5e9" radius={[4, 4, 0, 0]} />
              </BarChart>
            </ResponsiveContainer>
          ) : (
            <EmptyState title="No category sales" description="Sales by category will appear here." />
          )}
        </div>
      </div>

      <div className="grid-2">
        <div className="card">
          <div className="card-title">
            <span>Low-Stock Products</span>
            <button className="btn btn-sm btn-secondary" onClick={() => onNavigate('inventory')}>Manage Inventory</button>
          </div>
          {data.lowStockProducts?.length > 0 ? (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr><th>SKU</th><th>Product</th><th>Stock</th><th>Reorder</th></tr>
                </thead>
                <tbody>
                  {data.lowStockProducts.map((p) => (
                    <tr key={p.productId}>
                      <td>{p.sku}</td>
                      <td>{p.productName}</td>
                      <td><span className="badge badge-danger">{p.stockQuantity}</span></td>
                      <td>{p.reorderLevel}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState title="All stock levels healthy" description="No products are at or below their reorder level." />
          )}
        </div>

        <div className="card">
          <div className="card-title">
            <span>Recent Sales</span>
            <button className="btn btn-sm btn-secondary" onClick={() => onNavigate('sales')}>View All</button>
          </div>
          {data.recentSales?.length > 0 ? (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr><th>Date</th><th>Product</th><th>Qty</th><th>Total</th></tr>
                </thead>
                <tbody>
                  {data.recentSales.map((s) => (
                    <tr key={s.saleId}>
                      <td>{s.transactionDate}</td>
                      <td>{s.productName}</td>
                      <td>{s.quantity}</td>
                      <td>{formatINR(s.totalAmount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <EmptyState title="No recent sales" description="Recorded and imported transactions appear here." />
          )}
        </div>
      </div>
    </div>
  );
}
