import React, { useState } from 'react';
import {
  LayoutDashboard, Package, Users, ShoppingCart, Boxes,
  BarChart3, TrendingUp, Database, Menu, X
} from 'lucide-react';
import DashboardPage from './pages/DashboardPage';
import ProductsPage from './pages/ProductsPage';
import CustomersPage from './pages/CustomersPage';
import SalesPage from './pages/SalesPage';
import InventoryPage from './pages/InventoryPage';
import AnalyticsPage from './pages/AnalyticsPage';
import ForecastingPage from './pages/ForecastingPage';
import DatasetManagementPage from './pages/DatasetManagementPage';

const NAV_ITEMS = [
  { id: 'dashboard', label: 'Dashboard', icon: LayoutDashboard },
  { id: 'products', label: 'Products', icon: Package },
  { id: 'customers', label: 'Customers', icon: Users },
  { id: 'sales', label: 'Sales', icon: ShoppingCart },
  { id: 'inventory', label: 'Inventory', icon: Boxes },
  { id: 'analytics', label: 'Analytics', icon: BarChart3 },
  { id: 'forecasting', label: 'Demand Forecasting', icon: TrendingUp },
  { id: 'datasets', label: 'Dataset Management', icon: Database },
];

export default function App() {
  const [active, setActive] = useState('dashboard');
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const activeNav = NAV_ITEMS.find((n) => n.id === active);

  const renderPage = () => {
    switch (active) {
      case 'dashboard': return <DashboardPage onNavigate={setActive} />;
      case 'products': return <ProductsPage />;
      case 'customers': return <CustomersPage />;
      case 'sales': return <SalesPage />;
      case 'inventory': return <InventoryPage />;
      case 'analytics': return <AnalyticsPage />;
      case 'forecasting': return <ForecastingPage />;
      case 'datasets': return <DatasetManagementPage />;
      default: return <DashboardPage onNavigate={setActive} />;
    }
  };

  return (
    <div className="app-layout">
      <aside className={`sidebar ${sidebarOpen ? 'open' : ''}`}>
        <div className="sidebar-brand">
          <BarChart3 size={22} color="#60a5fa" />
          <span>RetailPulse</span>
        </div>
        <nav>
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            return (
              <button
                key={item.id}
                className={`nav-item ${active === item.id ? 'active' : ''}`}
                onClick={() => { setActive(item.id); setSidebarOpen(false); }}
              >
                <Icon size={18} />
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>
      </aside>

      <main className="main-content">
        <header className="topbar">
          <div style={{ display: 'flex', alignItems: 'center', gap: 12 }}>
            <button
              className="mobile-menu-btn"
              onClick={() => setSidebarOpen((v) => !v)}
              aria-label="Toggle Menu"
            >
              {sidebarOpen ? <X size={20} /> : <Menu size={20} />}
            </button>
            <h1>{activeNav?.label}</h1>
          </div>
        </header>
        {renderPage()}
      </main>
    </div>
  );
}
