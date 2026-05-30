import { CheckCircle2, Eye, PackageCheck, Plus, ReceiptText, Send, Truck, X } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import orderApi from '../api/orderApi';
import productApi from '../api/productApi';
import Alert from '../components/Alert';
import PageHeader from '../components/PageHeader';
import Spinner from '../components/Spinner';
import { useAuth } from '../context/AuthContext';
import { getApiError } from '../utils/errors';
import { formatCurrency, formatDate } from '../utils/formatters';

const statusStyles = {
  PENDING: 'bg-amber-50 text-amber-800',
  CONFIRMED: 'bg-sky-50 text-sky-800',
  PROCESSING: 'bg-violet-50 text-violet-800',
  SHIPPED: 'bg-indigo-50 text-indigo-800',
  DELIVERED: 'bg-emerald-50 text-emerald-800',
  CANCELLED: 'bg-red-50 text-red-700',
};

const workflowActions = {
  PENDING: [
    { status: 'CONFIRMED', label: 'Confirm', icon: CheckCircle2, tone: 'btn-primary' },
    { status: 'CANCELLED', label: 'Cancel', icon: X, tone: 'btn-danger', cancel: true },
  ],
  CONFIRMED: [
    { status: 'PROCESSING', label: 'Process', icon: PackageCheck, tone: 'btn-primary' },
    { status: 'CANCELLED', label: 'Cancel', icon: X, tone: 'btn-danger', cancel: true },
  ],
  PROCESSING: [{ status: 'SHIPPED', label: 'Ship', icon: Truck, tone: 'btn-primary' }],
  SHIPPED: [{ status: 'DELIVERED', label: 'Deliver', icon: Send, tone: 'btn-primary' }],
};

export default function Orders() {
  const { user } = useAuth();
  const isAdmin = String(user?.role || '').toUpperCase() === 'ADMIN';
  const [orders, setOrders] = useState([]);
  const [products, setProducts] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [selectedOrder, setSelectedOrder] = useState(null);
  const [historyOrder, setHistoryOrder] = useState(null);
  const [history, setHistory] = useState([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [selectedCustomerId, setSelectedCustomerId] = useState('');
  const [selectedProductId, setSelectedProductId] = useState('');
  const [quantity, setQuantity] = useState('1');
  const [paymentMethod, setPaymentMethod] = useState('CASH_ON_DELIVERY');
  const [customerForm, setCustomerForm] = useState({ name: '', email: '', password: '' });
  const [loading, setLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const [workflowBusyId, setWorkflowBusyId] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadOrders = async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await orderApi.get('/orders');
      setOrders(Array.isArray(data?.data) ? data.data : []);
    } catch (err) {
      setError(getApiError(err, 'Unable to load orders.'));
    } finally {
      setLoading(false);
    }
  };

  const loadProducts = async () => {
    try {
      const { data } = await productApi.get('/products');
      const productList = Array.isArray(data?.data) ? data.data : [];
      setProducts(productList);
      setSelectedProductId((current) => current || String(productList[0]?.id || ''));
    } catch (err) {
      setError(getApiError(err, 'Unable to load products for order creation.'));
    }
  };

  const loadCustomers = async () => {
    if (!isAdmin) return;
    try {
      const { data } = await orderApi.get('/customers');
      const customerList = Array.isArray(data?.data) ? data.data : [];
      setCustomers(customerList);
      setSelectedCustomerId((current) => current || String(customerList[0]?.id || ''));
    } catch (err) {
      setError(getApiError(err, 'Unable to load customers.'));
    }
  };

  useEffect(() => {
    loadOrders();
    loadProducts();
    loadCustomers();
  }, [isAdmin]);

  const filteredOrders = useMemo(() => {
    if (statusFilter === 'ALL') return orders;
    return orders.filter((order) => order.status === statusFilter);
  }, [orders, statusFilter]);

  const customerById = useMemo(() => {
    return customers.reduce((map, customer) => {
      map[customer.id] = customer;
      return map;
    }, {});
  }, [customers]);

  const customerLabel = (order) => {
    const customer = customerById[order.userId];
    return customer ? `${customer.name} (${customer.email})` : order.customerName || order.customer || `User #${order.userId}`;
  };

  const createDraftOrder = async () => {
    setError('');
    setSuccess('');
    const customerId = isAdmin ? selectedCustomerId : user?.id;
    if (!customerId) {
      setError(isAdmin ? 'Select a customer before creating an order.' : 'Unable to identify the logged-in customer.');
      return;
    }
    if (!selectedProductId) {
      setError('Select a product before creating an order.');
      return;
    }

    setCreating(true);
    try {
      const { data } = await orderApi.post('/orders', {
        userId: Number(customerId),
        paymentMethod,
        items: [
          {
            productId: Number(selectedProductId),
            quantity: Number(quantity),
            warehouse: 'MAIN',
          },
        ],
      });
      const createdOrder = data?.data;
      if (createdOrder) {
        setOrders((current) => [createdOrder, ...current]);
        setSelectedOrder(createdOrder);
      }
    } catch (err) {
      setError(getApiError(err, 'Unable to create order.'));
    } finally {
      setCreating(false);
    }
  };

  const createCustomer = async (event) => {
    event.preventDefault();
    setError('');
    setSuccess('');
    try {
      const { data } = await orderApi.post('/customers', customerForm);
      const customer = data?.data;
      if (customer) {
        setCustomers((current) => [...current, customer].sort((a, b) => a.name.localeCompare(b.name)));
        setSelectedCustomerId(String(customer.id));
        setCustomerForm({ name: '', email: '', password: '' });
      }
    } catch (err) {
      setError(getApiError(err, 'Unable to create customer.'));
    }
  };

  const runWorkflowAction = async (order, action) => {
    setError('');
    setSuccess('');
    setWorkflowBusyId(order.id);
    try {
      const request = action.cancel
        ? orderApi.put(`/orders/${order.id}/cancel`)
        : orderApi.put(`/orders/${order.id}/status`, { status: action.status });
      const { data } = await request;
      const updatedOrder = data?.data;
      if (updatedOrder) {
        setOrders((current) => current.map((item) => (item.id === updatedOrder.id ? updatedOrder : item)));
        setSelectedOrder((current) => (current?.id === updatedOrder.id ? updatedOrder : current));
      }
    } catch (err) {
      setError(getApiError(err, 'Unable to update order workflow.'));
    } finally {
      setWorkflowBusyId(null);
    }
  };

  const openHistory = async (order) => {
    setError('');
    setHistoryOrder(order);
    setHistory([]);
    try {
      const { data } = await orderApi.get(`/orders/${order.id}/history`);
      setHistory(Array.isArray(data?.data) ? data.data : []);
    } catch (err) {
      setError(getApiError(err, 'Unable to load order history.'));
    }
  };

  const generateInvoice = async (order) => {
    setError('');
    setSuccess('');
    setWorkflowBusyId(order.id);
    try {
      const { data } = await orderApi.post(`/invoices/orders/${order.id}`);
      const invoice = data?.data;
      setSuccess(invoice ? `Invoice ${invoice.invoiceNumber} generated.` : 'Invoice generated.');
    } catch (err) {
      setError(getApiError(err, 'Unable to generate invoice.'));
    } finally {
      setWorkflowBusyId(null);
    }
  };

  return (
    <section>
      <PageHeader
        title="Orders"
        description="Track wholesale orders, customer references, totals, and fulfillment status."
        actions={<button className="btn-primary" onClick={createDraftOrder} disabled={creating}><Plus className="h-4 w-4" />{creating ? 'Creating...' : 'New order'}</button>}
      />

      {isAdmin ? (
        <form className="panel mb-4 grid gap-3 p-4 lg:grid-cols-[1fr_1fr_12rem_10rem]" onSubmit={createCustomer}>
          <input className="input" placeholder="Customer name" value={customerForm.name} onChange={(event) => setCustomerForm((current) => ({ ...current, name: event.target.value }))} />
          <input className="input" placeholder="Customer email" type="email" value={customerForm.email} onChange={(event) => setCustomerForm((current) => ({ ...current, email: event.target.value }))} />
          <input className="input" placeholder="Password" type="password" value={customerForm.password} onChange={(event) => setCustomerForm((current) => ({ ...current, password: event.target.value }))} />
          <button className="btn-secondary" type="submit">Add Customer</button>
        </form>
      ) : null}

      <div className="panel mb-4 grid gap-3 p-4 lg:grid-cols-[1fr_1fr_9rem_12rem_12rem]">
        {isAdmin ? (
          <select className="input" value={selectedCustomerId} onChange={(event) => setSelectedCustomerId(event.target.value)}>
            {customers.map((customer) => (
              <option key={customer.id} value={customer.id}>{customer.name} - {customer.email}</option>
            ))}
            {!customers.length ? <option value="">No customers available</option> : null}
          </select>
        ) : (
          <div className="input flex items-center text-zinc-600">{user?.email || 'Current customer'}</div>
        )}
        <select className="input" value={selectedProductId} onChange={(event) => setSelectedProductId(event.target.value)}>
          {products.map((product) => (
            <option key={product.id} value={product.id}>
              {product.name} - {formatCurrency(product.price)}
            </option>
          ))}
          {!products.length ? <option value="">No products available</option> : null}
        </select>
        <input className="input" min="1" type="number" value={quantity} onChange={(event) => setQuantity(event.target.value)} />
        <select className="input" value={paymentMethod} onChange={(event) => setPaymentMethod(event.target.value)}>
          <option value="CASH_ON_DELIVERY">Cash on delivery</option>
          <option value="UPI">UPI</option>
        </select>
        <button className="btn-primary" onClick={createDraftOrder} disabled={creating || !products.length}>
          <Plus className="h-4 w-4" /> Create Order
        </button>
      </div>

      <div className="mb-4 flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
        <div className="space-y-2">
          <Alert message={error} />
          <Alert type="success" message={success} />
        </div>
        <select className="input max-w-xs" value={statusFilter} onChange={(event) => setStatusFilter(event.target.value)}>
          {['ALL', 'PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED'].map((status) => (
            <option key={status} value={status}>{status}</option>
          ))}
        </select>
      </div>

      <div className="panel overflow-hidden">
        {loading ? (
          <div className="p-5"><Spinner label="Loading orders" /></div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-zinc-200 text-sm">
              <thead className="bg-zinc-50 text-left text-xs font-bold uppercase text-zinc-500">
                <tr>
                  <th className="px-4 py-3">Order</th>
                  <th className="px-4 py-3">Customer</th>
                  <th className="px-4 py-3">Date</th>
                  <th className="px-4 py-3">Total</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Payment</th>
                  <th className="px-4 py-3 text-right">Workflow</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100 bg-white">
                {filteredOrders.map((order) => (
                  <tr key={order.id} className="hover:bg-zinc-50">
                    <td className="px-4 py-3 font-semibold text-zinc-950">#{order.id}</td>
                    <td className="px-4 py-3 text-zinc-700">{customerLabel(order)}</td>
                    <td className="px-4 py-3 text-zinc-600">{formatDate(order.createdAt || order.orderDate)}</td>
                    <td className="px-4 py-3 font-semibold text-zinc-900">{formatCurrency(order.totalAmount || order.total || order.amount)}</td>
                    <td className="px-4 py-3">
                      <span className={`rounded-md px-2 py-1 text-xs font-bold ${statusStyles[order.status] || 'bg-zinc-100 text-zinc-700'}`}>
                        {order.status || 'PENDING'}
                      </span>
                    </td>
                    <td className="px-4 py-3 text-zinc-600">
                      <div className="font-medium text-zinc-800">{order.paymentMethod || 'CASH_ON_DELIVERY'}</div>
                      <div className="text-xs">{order.paymentStatus || 'PENDING'}</div>
                    </td>
                    <td className="px-4 py-3 text-right">
                      <div className="flex flex-wrap justify-end gap-2">
                        {(workflowActions[order.status] || []).map((action) => {
                          const Icon = action.icon;
                          return (
                            <button key={action.status} className={`${action.tone} h-9 px-3 text-xs`} disabled={workflowBusyId === order.id} onClick={() => runWorkflowAction(order, action)}>
                              <Icon className="h-4 w-4" /> {action.label}
                            </button>
                          );
                        })}
                        <button className="btn-secondary h-9 px-3 text-xs" onClick={() => openHistory(order)}>
                          History
                        </button>
                        {!['CANCELLED'].includes(order.status) ? (
                          <button className="btn-secondary h-9 px-3 text-xs" disabled={workflowBusyId === order.id} onClick={() => generateInvoice(order)}>
                            <ReceiptText className="h-4 w-4" /> Invoice
                          </button>
                        ) : null}
                        <button className="btn-secondary h-9 w-9 p-0" onClick={() => setSelectedOrder(order)} aria-label={`View order ${order.id}`}>
                          <Eye className="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!filteredOrders.length ? <p className="p-5 text-sm text-zinc-500">No orders found.</p> : null}
          </div>
        )}
      </div>

      {selectedOrder ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-zinc-950/50 px-4">
          <div className="w-full max-w-2xl rounded-lg bg-white p-5 shadow-soft">
            <div className="mb-4 flex items-center justify-between">
              <div>
                <h2 className="text-lg font-bold text-zinc-950">Order #{selectedOrder.id}</h2>
                <p className="text-sm text-zinc-500">{customerLabel(selectedOrder)}</p>
              </div>
              <button className="btn-secondary h-9 w-9 p-0" onClick={() => setSelectedOrder(null)} aria-label="Close details">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="mt-3 grid gap-3 sm:grid-cols-2">
              <div className="rounded-lg border border-zinc-200 p-3">
                <p className="text-xs font-medium text-zinc-500">Payment Method</p>
                <p className="mt-1 font-bold text-zinc-950">{selectedOrder.paymentMethod || 'CASH_ON_DELIVERY'}</p>
              </div>
              <div className="rounded-lg border border-zinc-200 p-3">
                <p className="text-xs font-medium text-zinc-500">Payment Status</p>
                <p className="mt-1 font-bold text-zinc-950">{selectedOrder.paymentStatus || 'PENDING'}</p>
              </div>
            </div>
            <div className="grid gap-3 sm:grid-cols-3">
              <div className="rounded-lg border border-zinc-200 p-3">
                <p className="text-xs font-medium text-zinc-500">Status</p>
                <p className="mt-1 font-bold text-zinc-950">{selectedOrder.status || 'PENDING'}</p>
              </div>
              <div className="rounded-lg border border-zinc-200 p-3">
                <p className="text-xs font-medium text-zinc-500">Date</p>
                <p className="mt-1 font-bold text-zinc-950">{formatDate(selectedOrder.createdAt || selectedOrder.orderDate)}</p>
              </div>
              <div className="rounded-lg border border-zinc-200 p-3">
                <p className="text-xs font-medium text-zinc-500">Total</p>
                <p className="mt-1 font-bold text-zinc-950">{formatCurrency(selectedOrder.totalAmount || selectedOrder.total || selectedOrder.amount)}</p>
              </div>
            </div>
            <div className="mt-5">
              <h3 className="mb-2 text-sm font-bold text-zinc-950">Items</h3>
              <div className="divide-y divide-zinc-100 rounded-lg border border-zinc-200">
                {(selectedOrder.items || []).map((item, index) => (
                  <div key={`${item.productId || item.name}-${index}`} className="flex justify-between gap-3 p-3 text-sm">
                    <span className="font-medium text-zinc-800">{item.name || item.productName || 'Product'}</span>
                    <span className="text-zinc-600">Qty {item.quantity || 1}</span>
                  </div>
                ))}
                {!(selectedOrder.items || []).length ? <p className="p-3 text-sm text-zinc-500">No line items available.</p> : null}
              </div>
            </div>
          </div>
        </div>
      ) : null}

      {historyOrder ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-zinc-950/50 px-4">
          <div className="w-full max-w-xl rounded-lg bg-white p-5 shadow-soft">
            <div className="mb-4 flex items-center justify-between">
              <div>
                <h2 className="text-lg font-bold text-zinc-950">Order #{historyOrder.id} History</h2>
                <p className="text-sm text-zinc-500">{customerLabel(historyOrder)}</p>
              </div>
              <button className="btn-secondary h-9 w-9 p-0" onClick={() => setHistoryOrder(null)} aria-label="Close history">
                <X className="h-4 w-4" />
              </button>
            </div>
            <div className="divide-y divide-zinc-100 rounded-lg border border-zinc-200">
              {history.map((entry) => (
                <div key={entry.id} className="p-3 text-sm">
                  <div className="font-semibold text-zinc-900">
                    {entry.previousStatus || 'CREATED'} to {entry.newStatus}
                  </div>
                  <div className="mt-1 text-zinc-500">
                    {formatDate(entry.changedAt)} by {entry.changedBy}
                  </div>
                </div>
              ))}
              {!history.length ? <p className="p-3 text-sm text-zinc-500">No history entries found.</p> : null}
            </div>
          </div>
        </div>
      ) : null}
    </section>
  );
}
