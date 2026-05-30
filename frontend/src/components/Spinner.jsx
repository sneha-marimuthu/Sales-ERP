export default function Spinner({ label = 'Loading' }) {
  return (
    <div className="flex items-center gap-2 text-sm font-medium text-zinc-600" role="status" aria-live="polite">
      <span className="h-4 w-4 animate-spin rounded-full border-2 border-zinc-300 border-t-emerald-700" />
      <span>{label}</span>
    </div>
  );
}
