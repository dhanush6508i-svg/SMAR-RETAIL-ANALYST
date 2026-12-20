const API_BASE = (import.meta.env.VITE_API_URL || 'http://localhost:8080/api').replace(/\/+$/, '');

async function request(path, options = {}) {
  const res = await fetch(`${API_BASE}${path}`, options);
  if (res.status === 204) return null;

  const contentType = res.headers.get('content-type') || '';
  const data = contentType.includes('application/json') ? await res.json() : await res.text();

  if (!res.ok) {
    const msg = (data && data.message) || (typeof data === 'string' && data) || `Request failed (${res.status})`;
    throw new Error(msg);
  }
  return data;
}

export const api = {
  // Dashboard
  getDashboard: () => request('/dashboard'),

  // Products
  getProducts: (search = '', category = '') => {
    const params = new URLSearchParams();
    if (search) params.append('search', search);
    if (category) params.append('category', category);
    return request(`/products?${params.toString()}`);
  },
  getProductCategories: () => request('/products/categories'),
  createProduct: (body) => request('/products', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }),
  updateProduct: (id, body) => request(`/products/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }),
  deleteProduct: (id) => request(`/products/${id}`, { method: 'DELETE' }),

  // Customers
  getCustomers: (search = '', city = '') => {
    const params = new URLSearchParams();
    if (search) params.append('search', search);
    if (city) params.append('city', city);
    return request(`/customers?${params.toString()}`);
  },
  getCustomerCities: () => request('/customers/cities'),
  createCustomer: (body) => request('/customers', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }),
  updateCustomer: (id, body) => request(`/customers/${id}`, {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }),
  deleteCustomer: (id) => request(`/customers/${id}`, { method: 'DELETE' }),

  // Sales
  getSales: ({ startDate = '', endDate = '', productId = '', search = '' } = {}) => {
    const params = new URLSearchParams();
    if (startDate) params.append('startDate', startDate);
    if (endDate) params.append('endDate', endDate);
    if (productId) params.append('productId', productId);
    if (search) params.append('search', search);
    return request(`/sales?${params.toString()}`);
  },
  recordSale: (body) => request('/sales', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }),

  // Inventory
  getInventoryOverview: () => request('/inventory/overview'),
  adjustInventory: (productId, body) => request(`/inventory/${productId}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(body),
  }),
  getInventoryTransactions: () => request('/inventory/transactions'),

  // Analytics
  getAnalytics: (startDate = '', endDate = '') => {
    const params = new URLSearchParams();
    if (startDate) params.append('startDate', startDate);
    if (endDate) params.append('endDate', endDate);
    return request(`/analytics?${params.toString()}`);
  },

  // Forecasting
  getForecast: (productId, days = 14) => request(`/forecast/${productId}?days=${days}`),

  // Dataset Management
  previewDataset: (type, file) => {
    const fd = new FormData();
    fd.append('type', type);
    fd.append('file', file);
    return request('/datasets/preview', { method: 'POST', body: fd });
  },
  importDataset: (type, file) => {
    const fd = new FormData();
    fd.append('type', type);
    fd.append('file', file);
    return request('/datasets/import', { method: 'POST', body: fd });
  },
  getImportHistory: () => request('/datasets/history'),
  getTemplateUrl: (type, format) => `${API_BASE}/datasets/templates/${type}/${format}`,
};

export const formatINR = (val) => {
  const num = Number(val || 0);
  return new Intl.NumberFormat('en-IN', {
    style: 'currency',
    currency: 'INR',
    maximumFractionDigits: 2,
  }).format(num);
};
