import React, { useEffect, useState } from 'react';
import { Plus, Pencil, Trash2 } from 'lucide-react';
import { api } from '../services/api';
import AlertBanner from '../components/AlertBanner';
import EmptyState from '../components/EmptyState';

const EMPTY = { customerCode: '', customerName: '', email: '', phoneNumber: '', city: '', registrationDate: '' };

export default function CustomersPage() {
  const [customers, setCustomers] = useState([]);
  const [cities, setCities] = useState([]);
  const [search, setSearch] = useState('');
  const [city, setCity] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [editingId, setEditingId] = useState(null);
  const [form, setForm] = useState(EMPTY);

  const load = async () => {
    setLoading(true);
    try {
      const [list, cityList] = await Promise.all([
        api.getCustomers(search, city),
        api.getCustomerCities(),
      ]);
      setCustomers(list);
      setCities(cityList);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => { load(); }, [search, city]);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    const payload = { ...form, registrationDate: form.registrationDate || null };
    try {
      if (editingId) {
        await api.updateCustomer(editingId, payload);
        setSuccess('Customer updated.');
      } else {
        await api.createCustomer(payload);
        setSuccess('Customer added.');
      }
      setModalOpen(false);
      load();
    } catch (err) {
      setError(err.message);
    }
  };

  const handleDelete = async (c) => {
    if (!window.confirm(`Delete customer "${c.customerName}"?`)) return;
    try {
      await api.deleteCustomer(c.customerId);
      setSuccess('Customer deleted.');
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
            placeholder="Search by name, code, or email..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            style={{ flex: 1, minWidth: 220 }}
          />
          <select value={city} onChange={(e) => setCity(e.target.value)}>
            <option value="">All Cities</option>
            {cities.map((c) => <option key={c} value={c}>{c}</option>)}
          </select>
          <button className="btn btn-primary" onClick={() => { setEditingId(null); setForm(EMPTY); setModalOpen(true); }}>
            <Plus size={16} /> Add Customer
          </button>
        </div>

        {loading ? <p>Loading customers...</p> : customers.length === 0 ? (
          <EmptyState title="No customers found" description="Add customers manually or import a Customer dataset." />
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Code</th><th>Name</th><th>Email</th><th>Phone</th><th>City</th><th>Registered</th><th>Actions</th>
                </tr>
              </thead>
              <tbody>
                {customers.map((c) => (
                  <tr key={c.customerId}>
                    <td><strong>{c.customerCode}</strong></td>
                    <td>{c.customerName}</td>
                    <td>{c.email || '—'}</td>
                    <td>{c.phoneNumber || '—'}</td>
                    <td>{c.city || '—'}</td>
                    <td>{c.registrationDate}</td>
                    <td style={{ display: 'flex', gap: 6 }}>
                      <button className="btn btn-sm btn-secondary" onClick={() => {
                        setEditingId(c.customerId);
                        setForm({
                          customerCode: c.customerCode,
                          customerName: c.customerName,
                          email: c.email || '',
                          phoneNumber: c.phoneNumber || '',
                          city: c.city || '',
                          registrationDate: c.registrationDate || '',
                        });
                        setModalOpen(true);
                      }}><Pencil size={14} /></button>
                      <button className="btn btn-sm btn-danger" onClick={() => handleDelete(c)}><Trash2 size={14} /></button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {modalOpen && (
        <div className="modal-backdrop">
          <div className="modal">
            <h2 style={{ marginBottom: 16 }}>{editingId ? 'Edit Customer' : 'Add Customer'}</h2>
            <form onSubmit={handleSubmit}>
              <div className="form-grid">
                <div className="form-group">
                  <label htmlFor="cCode">Customer Code *</label>
                  <input id="cCode" required value={form.customerCode} onChange={(e) => setForm({ ...form, customerCode: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="cName">Customer Name *</label>
                  <input id="cName" required value={form.customerName} onChange={(e) => setForm({ ...form, customerName: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="cEmail">Email</label>
                  <input id="cEmail" type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="cPhone">Phone</label>
                  <input id="cPhone" value={form.phoneNumber} onChange={(e) => setForm({ ...form, phoneNumber: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="cCity">City</label>
                  <input id="cCity" value={form.city} onChange={(e) => setForm({ ...form, city: e.target.value })} />
                </div>
                <div className="form-group">
                  <label htmlFor="cReg">Registration Date</label>
                  <input id="cReg" type="date" value={form.registrationDate} onChange={(e) => setForm({ ...form, registrationDate: e.target.value })} />
                </div>
              </div>
              <div style={{ display: 'flex', justifyContent: 'flex-end', gap: 10, marginTop: 20 }}>
                <button type="button" className="btn btn-secondary" onClick={() => setModalOpen(false)}>Cancel</button>
                <button type="submit" className="btn btn-primary">{editingId ? 'Save Changes' : 'Create Customer'}</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}
