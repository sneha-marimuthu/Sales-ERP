import { Minus, Plus } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import inventoryApi from '../api/inventoryApi';
import productApi from '../api/productApi';
import Alert from '../components/Alert';
import PageHeader from '../components/PageHeader';
import Spinner from '../components/Spinner';
import { getApiError } from '../utils/errors';

const defaultWarehouse = 'MAIN';

export default function Inventory() {
  const [products, setProducts] = useState([]);
  const [selectedProductId, setSelectedProductId] = useState('');
  const [warehouse, setWarehouse] = useState(defaultWarehouse);
  const [inventory, setInventory] = useState(null);
  const [history, setHistory] = useState([]);
  const [quantity, setQuantity] = useState(1);
  const [loading, setLoading] = useState(true);
  const [adjusting, setAdjusting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const selectedProduct = useMemo(
    () => products.find((product) => String(product.id) === String(selectedProductId)),
    [products, selectedProductId],
  );

  useEffect(() => {
    async function loadProducts() {
      setLoading(true);
      setError('');
      try {
        const { data } = await productApi.get('/products');
        const list = Array.isArray(data?.data) ? data.data : [];
        setProducts(list);
        if (list.length) setSelectedProductId(String(list[0].id));
      } catch (err) {
        setError(getApiError(err, 'Unable to load products for inventory.'));
      } finally {
        setLoading(false);
      }
    }

    loadProducts();
  }, []);

  useEffect(() => {
    if (!selectedProductId) return;

    async function loadInventory() {
      setError('');
      try {
        const [{ data: stockResponse }, { data: historyResponse }] = await Promise.all([
          inventoryApi.get(`/inventory/product/${selectedProductId}?warehouse=${encodeURIComponent(warehouse)}`),
          inventoryApi.get(`/inventory/history/${selectedProductId}`),
        ]);
        setInventory(stockResponse?.data || null);
        setHistory(Array.isArray(historyResponse?.data) ? historyResponse.data : []);
      } catch (err) {
        setInventory({
          productId: selectedProductId,
          productName: selectedProduct?.name,
          warehouse,
          stock: selectedProduct?.stockQuantity ?? selectedProduct?.stock ?? selectedProduct?.quantity ?? 0,
          reserved: selectedProduct?.reserved ?? 0,
        });
        setHistory([]);
        setError(getApiError(err, 'Using product stock because inventory detail is unavailable.'));
      }
    }

    loadInventory();
  }, [selectedProductId, selectedProduct, warehouse]);

  const adjustStock = async (direction) => {
    if (!selectedProductId || quantity <= 0) return;
    setAdjusting(true);
    setError('');
    setSuccess('');
    const endpoint = direction === 'add' ? '/inventory/add' : '/inventory/reduce';

    try {
      const payload = {
        productId: Number(selectedProductId),
        warehouse,
        quantity: Number(quantity),
        reference: direction === 'add' ? 'MANUAL-STOCK-IN' : 'MANUAL-STOCK-OUT',
      };
      const { data } = await inventoryApi.post(endpoint, payload);
      setInventory(data?.data || null);
      const { data: historyResponse } = await inventoryApi.get(`/inventory/history/${selectedProductId}`);
      setHistory(Array.isArray(historyResponse?.data) ? historyResponse.data : []);
      setSuccess(direction === 'add' ? 'Stock added.' : 'Stock reduced.');
    } catch (err) {
      setError(getApiError(err, 'Unable to adjust stock.'));
    } finally {
      setAdjusting(false);
    }
  };

  return (
    <section>
      <PageHeader title="Inventory" description="Review available stock and post controlled stock adjustments." />

      <div className="mb-4 space-y-2">
        <Alert message={error} type={error.startsWith('Using') ? 'info' : 'error'} />
        <Alert type="success" message={success} />
      </div>

      {loading ? (
        <Spinner label="Loading inventory" />
      ) : (
        <div className="grid gap-4 lg:grid-cols-[0.9fr_1.1fr]">
          <div className="panel p-5">
            <h2 className="mb-4 text-base font-bold text-zinc-950">Select Product</h2>
            <select className="input" value={selectedProductId} onChange={(event) => setSelectedProductId(event.target.value)}>
              {products.map((product) => (
                <option key={product.id} value={product.id}>{product.name} {product.sku ? `(${product.sku})` : ''}</option>
              ))}
            </select>

            <div className="mt-5 space-y-2">
              <label className="label" htmlFor="warehouse">Warehouse</label>
              <input id="warehouse" className="input" value={warehouse} onChange={(event) => setWarehouse(event.target.value.toUpperCase())} />
            </div>

            <div className="mt-5 space-y-2">
              <label className="label" htmlFor="quantity">Adjustment quantity</label>
              <input id="quantity" className="input" type="number" min="1" value={quantity} onChange={(event) => setQuantity(Number(event.target.value))} />
            </div>

            <div className="mt-5 grid grid-cols-2 gap-2">
              <button className="btn-primary" onClick={() => adjustStock('add')} disabled={adjusting}>
                <Plus className="h-4 w-4" /> Add
              </button>
              <button className="btn-secondary" onClick={() => adjustStock('reduce')} disabled={adjusting}>
                <Minus className="h-4 w-4" /> Reduce
              </button>
            </div>
          </div>

          <div className="panel p-5">
            <h2 className="mb-4 text-base font-bold text-zinc-950">Stock Detail</h2>
            {inventory ? (
              <div className="grid gap-4 sm:grid-cols-3">
                <div className="rounded-lg border border-zinc-200 p-4">
                  <p className="text-sm text-zinc-500">Product</p>
                  <p className="mt-2 text-lg font-bold text-zinc-950">{inventory.productName || selectedProduct?.name || '-'}</p>
                  <p className="mt-1 text-xs font-semibold uppercase text-zinc-500">{inventory.warehouse || warehouse}</p>
                </div>
                <div className="rounded-lg border border-zinc-200 p-4">
                  <p className="text-sm text-zinc-500">Available</p>
                  <p className="mt-2 text-3xl font-bold text-emerald-800">{inventory.availableQuantity ?? inventory.stock ?? inventory.available ?? 0}</p>
                </div>
                <div className="rounded-lg border border-zinc-200 p-4">
                  <p className="text-sm text-zinc-500">Reserved</p>
                  <p className="mt-2 text-3xl font-bold text-zinc-950">{inventory.reservedQuantity ?? inventory.reserved ?? 0}</p>
                </div>
              </div>
            ) : (
              <p className="text-sm text-zinc-500">Choose a product to view stock.</p>
            )}

            <div className="mt-6">
              <h3 className="mb-3 text-sm font-bold uppercase tracking-wide text-zinc-500">Recent Movements</h3>
              {history.length ? (
                <div className="overflow-x-auto">
                  <table className="min-w-full divide-y divide-zinc-200 text-sm">
                    <thead className="bg-zinc-50 text-left text-xs font-bold uppercase text-zinc-500">
                      <tr>
                        <th className="px-3 py-2">Type</th>
                        <th className="px-3 py-2">Qty</th>
                        <th className="px-3 py-2">Warehouse</th>
                        <th className="px-3 py-2">Reference</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-zinc-100">
                      {history.slice(0, 6).map((item) => (
                        <tr key={item.id}>
                          <td className="px-3 py-2 font-semibold text-zinc-950">{item.type}</td>
                          <td className="px-3 py-2 text-zinc-700">{item.quantity}</td>
                          <td className="px-3 py-2 text-zinc-700">{item.warehouse || '-'}</td>
                          <td className="px-3 py-2 text-zinc-700">{item.reference || '-'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              ) : (
                <p className="text-sm text-zinc-500">No stock movements recorded yet.</p>
              )}
            </div>
          </div>
        </div>
      )}
    </section>
  );
}
