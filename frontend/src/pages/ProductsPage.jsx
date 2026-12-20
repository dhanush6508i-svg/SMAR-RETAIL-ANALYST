import React, { useEffect, useState } from 'react';
import { Plus, Pencil, Trash2 } from 'lucide-react';
import { api, formatINR } from '../services/api';
import AlertBanner from '../components/AlertBanner';
import EmptyState from '../components/EmptyState';

const EMPTY_FORM = {
  sku: '', productName: '', category: '', price: '', stockQuantity: 0, reorderLevel: 10,
};

export default function ProductsPage() {
  const [products, setProducts] = useState([]);
  const [categories, setCategories] = useState([]);
  const [search, setSearch] = useState('');
  const [category, setCategory] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(EMPTY_FORM);

  const load = async () => {
    setLoading(true);
    try {
      const [list, cats] = await Promise.all([
        api.getProducts(search, category),
        api.getProductCategories(),
      ]);
      setProducts(list);
      setCategories(cats);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, [search, category]);

  const openAdd = () => {
    setEditingId(null);
    setForm(EMPTY_FORM);
    setModalOpen(true);
  };

  const openEdit = (p) => {
    setEditingId(p.productId);
    setForm({
      sku: p.sku,
      productName: p.productName,
      category: p.category,
      price: p.price,
      stockQuantity: p.stockQuantity,
      reorderLevel: p.reorderLevel,
    });
    setModalOpen(true);
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    const payload = {
      ...form,
      price: Number(form.price),
      stockQuantity: Number(form.stockQuantity),
      reorderLevel: Number(form.reorderLevel),
    };
    try {
      if (editingId) {
        await api.updateProduct(editingId, payload);
        setSuccess('Product updated successfully.');
      } else {
        await api.createProduct(payload);
        setSuccess('Product added successfully.');
      }
      setModalOpen(false);
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  const handleDelete = async (p) => {
    if (!window.confirm(`Delete product "${p.productName}" (${p.sku})?`)) return;
    setError('');
    setSuccess('');
    try {
      await api.deleteProduct(p.productId);
      setSuccess('Product deleted.');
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
        <div className="toolbar">
          <input
            type="text"
            placeholder="Search by product name or SKU..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            style={{ flex: 1, minWidth: 220 }}
          />
          <select value={category} onChange={(e) => setCategory(e.target.value)}>
            <option value="">All Categories</option>
            {categories.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
          <button className="btn btn-primary" onClick={openAdd}>
            <Plus size={16} /> Add Product
          </button>
        </div>

        {loading ? (
          <p>Loading products...</p>
        ) : products.length === 0 ? (
          <EmptyState title="No products found" description="Add a product manually or upload a Products CSV/Excel file." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>ID</th><th>SKU</th><th>Product Name</th><th>Category</th>
                  <th>Price</th><th>Stock</th><th>Reorder</th><th>Status</th><th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {products.map((p) => {
                  const status = p.stockQuantity === 0 ? 'OUT' : p.stockQuantity <= p.reorderLevel ? 'LOW' : 'OK';
                  return (
                    <tr key={p.productId}>
                      <td>{p.productId}</td>
                      <td><strong>{p.sku}</strong></td>
                      <td>{p.productName}</td>
                      <td>{p.category}</td>
                      <td>{formatINR(p.price)}</td>
                      <td>{p.stockQuantity}</td>
                      <td>{p.reorderLevel}</td>
                      <td>
                        <span className={`badge ${status === 'OK' ? 'badge-success' : status === 'LOW' ? 'badge-warning' : 'badge-danger'}`}>
                          {status === 'OK' ? 'In Stock' : status === 'LOW' ? 'Low Stock' : 'Out of Stock'}
                        </span>
                      </td>
                      <td style={{ display: 'flex', gap: 6 }}>
                        <button className="btn btn-sm btn-secondary" onClick={() => openEdit(p)} aria-label="Edit">
                          <Pencil size={14} />
                        </button>
                        <button className="btn btn-sm btn-danger" onClick={() => handleDelete(p)} aria-label="Delete">
                          <Trash2 size={14} />
                        </button>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {modalOpen && (
        <div className="modal-backdrop">
          <div className="modal">
            <h2 style={{ marginBottom: 16 }}>{editingId ? 'Edit Product' : 'Add Product'}</h2>
            <form onSubmit={handleSubmit}>
              <div className="form-grid">
                <div className="form-group">
                  <label htmlFor="sku">SKU *</label>
                  <input id="sku" required value={form.sku} onChange={(e) => setForm({ ...form, sku: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="productName">Product Name *</label>
                  <input id="productName" required value={form.productName} onChange={(e) => setForm({ ...form, productName: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="category">Category *</label>
                  <input id="category" required value={form.category} onChange={(e) => setForm({ ...form, category: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="price">Price (INR) *</label>
                  <input id="price" type="number" step="0.01" min="0" required value={form.price} onChange={(e) => setForm({ ...form, price: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="stockQuantity">Stock Quantity *</label>
                  <input id="stockQuantity" type="number" min="0" required value={form.stockQuantity} onChange={(e) => setForm({ ...form, stockQuantity: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="reorderLevel">Reorder Level *</label>
                  <input id="reorderLevel" type="number" min="0" required value={form.reorderLevel} onChange={(e) => setForm({ ...form, reorderLevel: e.target.value })} />
                </div>
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 20 }}>
                <button type="button" className="btn btn-secondary" onClick={() => setModalOpen(false)}>Cancel</button>
                <button type="submit" className="btn btn-primary">{editingId ? 'Save Changes' : 'Create Product'}</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
