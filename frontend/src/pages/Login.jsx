import { LockKeyhole, Mail } from 'lucide-react';
import { useState } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import Alert from '../components/Alert';
import Spinner from '../components/Spinner';
import { useAuth } from '../context/AuthContext';
import { getApiError } from '../utils/errors';

const initialForm = {
  email: '',
  password: '',
};

export default function Login() {
  const { login, loading, isAuthenticated } = useAuth();
  const [form, setForm] = useState(initialForm);
  const [error, setError] = useState('');
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from?.pathname || '/';

  if (isAuthenticated) {
    return <Navigate to={redirectTo} replace />;
  }

  const updateField = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const submit = async (event) => {
    event.preventDefault();
    setError('');

    if (!form.email.includes('@')) {
      setError('Enter a valid email address.');
      return;
    }
    if (form.password.length < 6) {
      setError('Password must be at least 6 characters.');
      return;
    }

    try {
      await login(form);
      navigate(redirectTo, { replace: true });
    } catch (err) {
      setError(getApiError(err, 'Unable to sign in. Check your credentials.'));
    }
  };

  return (
    <main className="grid min-h-screen bg-zinc-100 lg:grid-cols-[minmax(0,0.95fr)_minmax(440px,1.05fr)]">
      <section className="hidden bg-zinc-950 px-10 py-12 text-white lg:flex lg:flex-col lg:justify-between">
        <div>
          <p className="text-sm font-semibold uppercase tracking-[0.18em] text-emerald-300">B2B ERP</p>
          <h1 className="mt-6 max-w-xl text-5xl font-bold tracking-normal">Wholesale operations, under control.</h1>
          <p className="mt-5 max-w-lg text-base leading-7 text-zinc-300">
            Manage product catalogs, stock movements, orders, and invoices from one focused admin workspace.
          </p>
        </div>
        <div className="grid max-w-xl grid-cols-3 gap-3">
          {['Inventory accuracy', 'Order visibility', 'Revenue tracking'].map((item) => (
            <div key={item} className="rounded-lg border border-white/10 bg-white/5 p-4 text-sm font-semibold text-zinc-100">
              {item}
            </div>
          ))}
        </div>
      </section>

      <section className="flex items-center justify-center px-4 py-10">
        <div className="w-full max-w-md">
          <div className="mb-8">
            <p className="text-sm font-semibold uppercase tracking-[0.16em] text-emerald-700">Admin Login</p>
            <h2 className="mt-3 text-3xl font-bold tracking-normal text-zinc-950">Sign in to ERP Admin</h2>
            <p className="mt-2 text-sm text-zinc-600">Use your administrator account to continue.</p>
          </div>

          <form className="panel space-y-5 p-6" onSubmit={submit}>
            <Alert message={error} />

            <div className="space-y-2">
              <label className="label" htmlFor="email">Email</label>
              <div className="relative">
                <Mail className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-zinc-400" />
                <input
                  id="email"
                  name="email"
                  className="input pl-9"
                  type="email"
                  autoComplete="email"
                  value={form.email}
                  onChange={updateField}
                  required
                />
              </div>
            </div>

            <div className="space-y-2">
              <label className="label" htmlFor="password">Password</label>
              <div className="relative">
                <LockKeyhole className="pointer-events-none absolute left-3 top-2.5 h-4 w-4 text-zinc-400" />
                <input
                  id="password"
                  name="password"
                  className="input pl-9"
                  type="password"
                  autoComplete="current-password"
                  value={form.password}
                  onChange={updateField}
                  required
                  minLength={6}
                />
              </div>
            </div>

            <button className="btn-primary w-full" type="submit" disabled={loading}>
              {loading ? <Spinner label="Signing in" /> : 'Sign in'}
            </button>
          </form>
        </div>
      </section>
    </main>
  );
}
