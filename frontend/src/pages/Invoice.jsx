import { CheckCircle2, Download, FileSearch, ReceiptText, RotateCcw, Search, X } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import orderApi from '../api/orderApi';
import Alert from '../components/Alert';
import PageHeader from '../components/PageHeader';
import Spinner from '../components/Spinner';
import { getApiError } from '../utils/errors';
import { formatCurrency, formatDate } from '../utils/formatters';

const statusStyles = {
  DRAFT: 'bg-zinc-100 text-zinc-700',
  ISSUED: 'bg-sky-50 text-sky-800',
  PAID: 'bg-emerald-50 text-emerald-800',
  CANCELLED: 'bg-red-50 text-red-700',
};

export default function Invoice() {
  const [invoices, setInvoices] = useState([]);
  const [selectedInvoice, setSelectedInvoice] = useState(null);
  const [query, setQuery] = useState('');
  const [loading, setLoading] = useState(true);
  const [busyId, setBusyId] = useState(null);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const loadInvoices = async () => {
    setLoading(true);
    setError('');
    try {
      const { data } = await orderApi.get('/invoices');
      setInvoices(Array.isArray(data?.data) ? data.data : []);
    } catch (err) {
      setError(getApiError(err, 'Unable to load invoices.'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadInvoices();
  }, []);

  const filteredInvoices = useMemo(() => {
    const normalized = query.trim().toLowerCase();
    if (!normalized) return invoices;
    return invoices.filter((invoice) =>
      [invoice.invoiceNumber, invoice.customerName, invoice.customerEmail, invoice.status, invoice.orderId]
        .filter(Boolean)
        .some((value) => String(value).toLowerCase().includes(normalized)),
    );
  }, [invoices, query]);

  const updateStatus = async (invoice, status) => {
    setBusyId(invoice.id);
    setError('');
    setSuccess('');
    try {
      const { data } = await orderApi.put(`/invoices/${invoice.id}/status`, { status });
      const updated = data?.data;
      if (updated) {
        setInvoices((current) => current.map((item) => (item.id === updated.id ? updated : item)));
        setSelectedInvoice((current) => (current?.id === updated.id ? updated : current));
        setSuccess(`Invoice ${updated.invoiceNumber} marked ${updated.status.toLowerCase()}.`);
      }
    } catch (err) {
      setError(getApiError(err, 'Unable to update invoice status.'));
    } finally {
      setBusyId(null);
    }
  };

  const downloadPdf = async (invoice) => {
    setBusyId(invoice.id);
    setError('');
    try {
      const response = await orderApi.get(`/invoices/${invoice.id}/pdf`, { responseType: 'blob' });
      const url = window.URL.createObjectURL(response.data);
      const link = document.createElement('a');
      link.href = url;
      link.download = `${invoice.invoiceNumber}.pdf`;
      link.click();
      window.URL.revokeObjectURL(url);
    } catch (err) {
      setError(getApiError(err, 'Unable to download invoice PDF.'));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <section>
      <PageHeader
        title="Invoices"
        description="Review GST invoices, payment status, PDF downloads, and customer billing totals."
        actions={<button className="btn-secondary" onClick={loadInvoices}><RotateCcw className="h-4 w-4" />Refresh</button>}
      />

      <div className="mb-4 grid gap-3 md:grid-cols-[1fr_auto]">
        <div className="relative">
          <Search className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-zinc-400" />
          <input
            className="input pl-9"
            placeholder="Search invoice, customer, order, or status"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </div>
        <div className="panel flex items-center gap-3 px-4 py-2 text-sm font-semibold text-zinc-700">
          <ReceiptText className="h-4 w-4 text-emerald-700" />
          {filteredInvoices.length} invoices
        </div>
      </div>

      <div className="mb-4 space-y-2">
        <Alert message={error} />
        <Alert type="success" message={success} />
      </div>

      <div className="panel overflow-hidden">
        {loading ? (
          <div className="p-5"><Spinner label="Loading invoices" /></div>
        ) : (
          <div className="overflow-x-auto">
            <table className="min-w-full divide-y divide-zinc-200 text-sm">
              <thead className="bg-zinc-50 text-left text-xs font-bold uppercase text-zinc-500">
                <tr>
                  <th className="px-4 py-3">Invoice</th>
                  <th className="px-4 py-3">Customer</th>
                  <th className="px-4 py-3">Issued</th>
                  <th className="px-4 py-3">Tax</th>
                  <th className="px-4 py-3">Total</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-zinc-100 bg-white">
                {filteredInvoices.map((invoice) => (
                  <tr key={invoice.id} className="hover:bg-zinc-50">
                    <td className="px-4 py-3">
                      <p className="font-semibold text-zinc-950">{invoice.invoiceNumber}</p>
                      <p className="text-xs text-zinc-500">Order #{invoice.orderId}</p>
                    </td>
                    <td className="px-4 py-3 text-zinc-700">
                      <p className="font-medium text-zinc-900">{invoice.customerName}</p>
                      <p className="text-xs text-zinc-500">{invoice.customerEmail}</p>
                    </td>
                    <td className="px-4 py-3 text-zinc-600">{formatDate(invoice.issuedAt)}</td>
                    <td className="px-4 py-3 text-zinc-900">{formatCurrency(invoice.gstTotal)}</td>
                    <td className="px-4 py-3 font-semibold text-zinc-950">{formatCurrency(invoice.totalAmount)}</td>
                    <td className="px-4 py-3">
                      <span className={`rounded-md px-2 py-1 text-xs font-bold ${statusStyles[invoice.status] || statusStyles.DRAFT}`}>
                        {invoice.status}
                      </span>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex flex-wrap justify-end gap-2">
                        {invoice.status === 'ISSUED' ? (
                          <button className="btn-primary h-9 px-3 text-xs" disabled={busyId === invoice.id} onClick={() => updateStatus(invoice, 'PAID')}>
                            <CheckCircle2 className="h-4 w-4" /> Paid
                          </button>
                        ) : null}
                        <button className="btn-secondary h-9 px-3 text-xs" disabled={busyId === invoice.id} onClick={() => downloadPdf(invoice)}>
                          <Download className="h-4 w-4" /> PDF
                        </button>
                        <button className="btn-secondary h-9 w-9 p-0" onClick={() => setSelectedInvoice(invoice)} aria-label={`View ${invoice.invoiceNumber}`}>
                          <FileSearch className="h-4 w-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
            {!filteredInvoices.length ? <p className="p-5 text-sm text-zinc-500">No invoices found.</p> : null}
          </div>
        )}
      </div>

      {selectedInvoice ? (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-zinc-950/50 px-4">
          <div className="w-full max-w-3xl rounded-lg bg-white p-5 shadow-soft">
            <div className="mb-4 flex items-center justify-between gap-3">
              <div>
                <h2 className="text-lg font-bold text-zinc-950">{selectedInvoice.invoiceNumber}</h2>
                <p className="text-sm text-zinc-500">{selectedInvoice.customerName} - Order #{selectedInvoice.orderId}</p>
              </div>
              <button className="btn-secondary h-9 w-9 p-0" onClick={() => setSelectedInvoice(null)} aria-label="Close invoice">
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="overflow-x-auto rounded-lg border border-zinc-200">
              <table className="min-w-full divide-y divide-zinc-200 text-sm">
                <thead className="bg-zinc-50 text-left text-xs font-bold uppercase text-zinc-500">
                  <tr>
                    <th className="px-4 py-3">Item</th>
                    <th className="px-4 py-3">Qty</th>
                    <th className="px-4 py-3">Taxable</th>
                    <th className="px-4 py-3">GST</th>
                    <th className="px-4 py-3 text-right">Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-zinc-100">
                  {(selectedInvoice.items || []).map((item) => (
                    <tr key={item.id}>
                      <td className="px-4 py-3">
                        <p className="font-medium text-zinc-950">{item.productName}</p>
                        <p className="text-xs text-zinc-500">{item.sku}</p>
                      </td>
                      <td className="px-4 py-3 text-zinc-700">{item.quantity}</td>
                      <td className="px-4 py-3 text-zinc-700">{formatCurrency(item.taxableAmount)}</td>
                      <td className="px-4 py-3 text-zinc-700">{formatCurrency(item.gstAmount)} ({item.gstPercent}%)</td>
                      <td className="px-4 py-3 text-right font-semibold text-zinc-950">{formatCurrency(item.lineTotal)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>

            <div className="mt-5 flex justify-end">
              <div className="w-full max-w-xs space-y-2 text-sm">
                <div className="flex justify-between"><span className="text-zinc-500">Subtotal</span><span className="font-medium">{formatCurrency(selectedInvoice.subtotal)}</span></div>
                <div className="flex justify-between"><span className="text-zinc-500">GST</span><span className="font-medium">{formatCurrency(selectedInvoice.gstTotal)}</span></div>
                <div className="flex justify-between border-t border-zinc-200 pt-2 text-base"><span className="font-bold">Total</span><span className="font-bold">{formatCurrency(selectedInvoice.totalAmount)}</span></div>
              </div>
            </div>
          </div>
        </div>
      ) : null}
    </section>
  );
}
