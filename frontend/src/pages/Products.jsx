import { Edit2, Plus, Search, Trash2, X } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import productApi from '../api/productApi';
import Alert from '../components/Alert';
import PageHeader from '../components/PageHeader';
import Spinner from '../components/Spinner';
import { getApiError } from '../utils/errors';
import { formatCurrency } from '../utils/formatters';

const emptyProduct = {
  name: '',
  sku: '',
  description: '',
  price: '',
  stockQuantity: '',
  category: '',
  gstPercent: '18',
};

export default function Products() {
  const [products, setProducts] = useState([]);
  const [form, setForm] = useState(emptyProduct);
  const [editingId, setEditingId] = useState(null);
  const [query, setQuery] = useState('');
  const [modalOpen, setModalOpen] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadProducts = async (searchTerm = query) => {
    setLoading(true);
    setError('');
    try {
      const normalizedSearch = searchTerm.trim();
      const endpoint = normalizedSearch
        ? `/products/search?keyword=${encodeURIComponent(normalizedSearch)}`
        : '/products';
      const { data } = await productApi.get(endpoint);
      setProducts(Array.isArray(data?.data) ? data.data : []);
    } catch (err) {
      setError(getApiError(err, 'Unable to load products.'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    const debounce = window.setTimeout(() => {
      loadProducts(query);
    }, 250);

    return () => window.clearTimeout(debounce);
  }, [query]);

  const filteredProducts = useMemo(() => {
    const normalized = query.trim().toLowerCase();
    if (!normalized) return products;
    return products.filter((product) =>
      [product.name, product.sku, product.category].filter(Boolean).some((value) => String(value).toLowerCase().includes(normalized)),
    );
  }, [products, query]);

  const openCreate = () => {
    setEditingId(null);
    setForm(emptyProduct);
    setModalOpen(true);
    setError('');
    setSuccess('');
  };

  const openEdit = (product) => {
    setEditingId(product.id);
    setForm({
      name: product.name || '',
      sku: product.sku || '',
      description: product.description || '',
      price: product.price ?? '',
      stockQuantity: product.stockQuantity ?? product.stock ?? product.quantity ?? '',
      category: product.category || '',
      gstPercent: product.gstPercent ?? '18',
    });
    setModalOpen(true);
    setError('');
    setSuccess('');
  };

  const updateField = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const saveProduct = async (event) => {
    event.preventDefault();
    setSaving(true);
    setError('');
    setSuccess('');

    const payload = {
      name: form.name.trim(),
      sku: form.sku.trim(),
      description: form.description.trim(),
      category: form.category.trim(),
      price: Number(form.price),
      stockQuantity: Number(form.stockQuantity),
      gstPercent: Number(form.gstPercent),
    };

    if (!payload.name.trim() || !payload.sku.trim()) {
      setError('Product name and SKU are required.');
      setSaving(false);
      return;
    }

    try {
      if (editingId) {
        await productApi.put(`/products/${editingId}`, payload);
        setSuccess('Product updated.');
      } else {
        await productApi.post('/products', payload);
        setSuccess('Product added.');
      }
      setModalOpen(false);
      await loadProducts(query);
    } catch (err) {
      setError(getApiError(err, 'Unable to save product.'));
    } finally {
      setSaving(false);
    }
  };

  const deleteProduct = async (productId) => {
    setError('');
    setSuccess('');
    try {
      await productApi.delete(`/products/${productId}`);
      setProducts((current) => current.filter((product) => product.id !== productId));
      setSuccess('Product deleted.');
    } catch (err) {
      setError(getApiError(err, 'Unable to delete product.'));
    }
  };

  return (
    <section>
      <PageHeader
        title="Products"
        description="Maintain wholesale catalog records, SKUs, pricing, and stock baselines."
        actions={<button className="btn-primary" onClick={openCreate}><Plus className="h-4 w-4" />Add product</button>}
      />

      <div className="mb-4 grid gap-3 md:grid-cols-[1fr_auto]">
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-zinc-400" />
          <input className="input pl-9" placeholder="Search by name, SKU, or category" value={query} onChange={(event) => setQuery(event.target.value)} />
        </div>
        <button className="btn-secondary" onClick={() => loadProducts(query)}>Refresh</button>
      </div>

      <div className="mb-4 space-y-2">
        <Alert message={error} />
        <Alert type="success" message={success} />
      </div>

      <div className="panel overflow-hidden">
        {loading ? (
          <div className="p-5"><Spinner label="Loading products" /></div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-zinc-200 text-sm">
              <thead className="bg-zinc-50 text-left text-xs font-bold uppercase text-zinc-500">
                <tr>
                  <th className="px-4 py-3">Product</th>
                  <th className="px-4 py-3">SKU</th>
                  <th className="px-4 py-3">Category</th>
                  <th className="px-4 py-3">Price</th>
                  <th className="px-4 py-3">Stock</th>
                  <th className="px-4 py-3">GST</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100 bg-white">
                {filteredProducts.map((product) => (
                  <tr key={product.id} className="hover:bg-zinc-50">
                    <td className="px-4 py-3 font-semibold text-zinc-950">{product.name}</td>
                    <td className="px-4 py-3 text-zinc-600">{product.sku || '-'}</td>
                    <td className="px-4 py-3 text-zinc-600">{product.category || '-'}</td>
                    <td className="px-4 py-3 text-zinc-900">{formatCurrency(product.price)}</td>
                    <td className="px-4 py-3 text-zinc-900">{product.stockQuantity ?? product.stock ?? product.quantity ?? 0}</td>
                    <td className="px-4 py-3 text-zinc-900">{product.gstPercent ?? 0}%</td>
                    <td className="px-4 py-3">
                      <div className="flex justify-end gap-2">
                        <button className="btn-secondary h-9 w-9 p-0" onClick={() => openEdit(product)} aria-label={`Edit ${product.name}`}>
                          <Edit2 className="h-4 w-4" />
                        </button>
                        <button className="btn-danger h-9 w-9 p-0" onClick={() => deleteProduct(product.id)} aria-label={`Delete ${product.name}`}>
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!filteredProducts.length ? <p className="p-5 text-sm text-zinc-500">No products found.</p> : null}
          </div>
        )}
      </div>

      {modalOpen ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-zinc-950/50 px-4">
          <form className="w-full max-w-xl rounded-lg bg-white p-5 shadow-soft" onSubmit={saveProduct}>
            <div className="mb-4 flex items-center justify-between">
              <h2 className="text-lg font-bold text-zinc-950">{editingId ? 'Edit product' : 'Add product'}</h2>
              <button type="button" className="btn-secondary h-9 w-9 p-0" onClick={() => setModalOpen(false)} aria-label="Close form">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="grid gap-4 sm:grid-cols-2">
              {[
                ['name', 'Product name', 'text'],
                ['sku', 'SKU', 'text'],
                ['category', 'Category', 'text'],
                ['price', 'Price', 'number'],
                ['stockQuantity', 'Stock', 'number'],
                ['gstPercent', 'GST %', 'number'],
              ].map(([name, label, type]) => (
                <div key={name} className="space-y-2">
                  <label className="label" htmlFor={name}>{label}</label>
                  <input id={name} name={name} className="input" type={type} min={type === 'number' ? 0 : undefined} step={type === 'number' ? '0.01' : undefined} value={form[name]} onChange={updateField} required={['name', 'sku', 'price', 'stockQuantity', 'gstPercent'].includes(name)} />
                </div>
              ))}
            </div>
            <div className="mt-4 space-y-2">
              <label className="label" htmlFor="description">Description</label>
              <textarea id="description" name="description" className="input min-h-24" value={form.description} onChange={updateField} placeholder="Optional product details" />
            </div>
            <div className="mt-5 flex justify-end gap-2">
              <button type="button" className="btn-secondary" onClick={() => setModalOpen(false)}>Cancel</button>
              <button type="submit" className="btn-primary" disabled={saving}>{saving ? 'Saving...' : 'Save product'}</button>
            </div>
          </form>
        </div>
      ) : null}
    </section>
  );
}
