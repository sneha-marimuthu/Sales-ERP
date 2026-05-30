import { Boxes, Package, ReceiptText, ShoppingCart } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import orderApi from '../api/orderApi';
import productApi from '../api/productApi';
import Alert from '../components/Alert';
import PageHeader from '../components/PageHeader';
import Spinner from '../components/Spinner';
import StatCard from '../components/StatCard';
import { formatCurrency } from '../utils/formatters';
import { getApiError } from '../utils/errors';

export default function Dashboard() {
  const [products, setProducts] = useState([]);
  const [orders, setOrders] = useState([]);
  const [invoiceMetrics, setInvoiceMetrics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let mounted = true;

    async function loadDashboard() {
      setLoading(true);
      setError('');
      try {
        const [productsResponse, ordersResponse, invoiceMetricsResponse] = await Promise.all([
          productApi.get('/products'),
          orderApi.get('/orders'),
          orderApi.get('/invoices/dashboard'),
        ]);
        if (!mounted) return;
        setProducts(Array.isArray(productsResponse.data?.data) ? productsResponse.data.data : []);
        setOrders(Array.isArray(ordersResponse.data?.data) ? ordersResponse.data.data : []);
        setInvoiceMetrics(invoiceMetricsResponse.data?.data || null);
      } catch (err) {
        if (mounted) setError(getApiError(err, 'Unable to load dashboard metrics.'));
      } finally {
        if (mounted) setLoading(false);
      }
    }

    loadDashboard();
    return () => {
      mounted = false;
    };
  }, []);

  const metrics = useMemo(() => {
    const revenue = orders.reduce((sum, order) => sum + Number(order.totalAmount || order.total || order.amount || 0), 0);
    const openOrders = orders.filter((order) => !['DELIVERED', 'CANCELLED'].includes(order.status)).length;
    const lowStock = products.filter((product) => Number(product.stockQuantity ?? product.stock ?? product.quantity ?? 0) <= 10).length;

    return {
      revenue: Number(invoiceMetrics?.totalRevenue ?? revenue),
      paidRevenue: Number(invoiceMetrics?.paidRevenue ?? 0),
      outstandingRevenue: Number(invoiceMetrics?.outstandingRevenue ?? 0),
      openOrders,
      lowStock,
    };
  }, [invoiceMetrics, orders, products]);

  return (
    <section>
      <PageHeader title="Dashboard" description="Operational summary for wholesale inventory, orders, and revenue." />
      {error ? <div className="mb-4"><Alert message={error} /></div> : null}

      {loading ? (
        <Spinner label="Loading dashboard" />
      ) : (
        <>
          <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-4">
            <StatCard label="Total Products" value={products.length} detail={`${metrics.lowStock} low stock items`} icon={Package} />
            <StatCard label="Total Orders" value={orders.length} detail={`${metrics.openOrders} currently open`} icon={ShoppingCart} tone="sky" />
            <StatCard label="Invoiced Revenue" value={formatCurrency(metrics.revenue)} detail="Issued and paid invoices" icon={ReceiptText} tone="amber" />
            <StatCard label="Paid Revenue" value={formatCurrency(metrics.paidRevenue)} detail={`${formatCurrency(metrics.outstandingRevenue)} outstanding`} icon={ReceiptText} tone="emerald" />
          </div>

          <div className="mt-6 grid gap-4 lg:grid-cols-[1.1fr_0.9fr]">
            <div className="panel p-5">
              <div className="mb-5 flex items-center justify-between">
                <h2 className="text-base font-bold text-zinc-950">Order Status</h2>
                <Boxes className="h-5 w-5 text-zinc-400" />
              </div>
              <div className="space-y-4">
                {['PENDING', 'CONFIRMED', 'SHIPPED', 'DELIVERED'].map((status) => {
                  const count = orders.filter((order) => order.status === status).length;
                  const percentage = orders.length ? Math.round((count / orders.length) * 100) : 0;
                  return (
                    <div key={status}>
                      <div className="mb-1 flex justify-between text-sm">
                        <span className="font-medium text-zinc-700">{status}</span>
                        <span className="text-zinc-500">{count}</span>
                      </div>
                      <div className="h-2 rounded-full bg-zinc-200">
                        <div className="h-2 rounded-full bg-emerald-700" style={{ width: `${percentage}%` }} />
                      </div>
                    </div>
                  );
                })}
              </div>
            </div>

            <div className="panel overflow-hidden">
              <div className="border-b border-zinc-200 p-5">
                <h2 className="text-base font-bold text-zinc-950">Recent Orders</h2>
              </div>
              <div className="divide-y divide-zinc-100">
                {orders.slice(0, 5).map((order) => (
                  <div key={order.id} className="flex items-center justify-between gap-3 p-4 text-sm">
                    <div>
                      <p className="font-semibold text-zinc-900">#{order.id}</p>
                      <p className="text-zinc-500">{order.customerName || order.customer || 'Wholesale customer'}</p>
                    </div>
                    <p className="font-semibold text-zinc-900">{formatCurrency(order.totalAmount || order.total || order.amount)}</p>
                  </div>
                ))}
                {!orders.length ? <p className="p-5 text-sm text-zinc-500">No orders available.</p> : null}
              </div>
            </div>
          </div>
        </>
      )}
    </section>
  );
}
