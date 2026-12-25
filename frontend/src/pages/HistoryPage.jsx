import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Trash2, Eye, History as HistoryIcon } from 'lucide-react';
import { api } from '../api/client';
import VerdictBadge from '../components/VerdictBadge';
import { formatDateTime, formatScamType } from '../utils/format';

export default function HistoryPage() {
  const [data, setData] = useState({ content: [], page: 0, totalPages: 0, totalElements: 0 });
  const [verdict, setVerdict] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadHistory = useCallback(() => {
    setLoading(true);
    setError('');
    api
      .listScans({ page, size: 10, verdict })
      .then((res) => setData(res))
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, [page, verdict]);

  useEffect(() => {
    loadHistory();
  }, [loadHistory]);

  const handleDelete = async (scanId) => {
    if (!window.confirm('Delete this scan permanently?')) return;
    try {
      await api.deleteScan(scanId);
      loadHistory();
    } catch (err) {
      setError(err.message);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold tracking-tight">Scan History</h1>
          <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
            Only your own scans are shown here. Stored text has phone numbers, accounts, and UPI IDs masked.
          </p>
        </div>
        <select
          value={verdict}
          onChange={(e) => { setVerdict(e.target.value); setPage(0); }}
          className="input-field w-44"
          aria-label="Filter by verdict"
        >
          <option value="">All verdicts</option>
          <option value="SAFE">Safe</option>
          <option value="SUSPICIOUS">Suspicious</option>
          <option value="LIKELY_SCAM">Likely Scam</option>
        </select>
      </div>

      {error && (
        <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300">
          {error}
        </div>
      )}

      {loading ? (
        <div className="flex min-h-[30vh] items-center justify-center">
          <div className="h-8 w-8 animate-spin rounded-full border-4 border-brand-600 border-t-transparent" />
        </div>
      ) : data.content.length === 0 ? (
        <div className="card p-10 text-center">
          <HistoryIcon className="mx-auto mb-3 h-10 w-10 text-slate-400" />
          <p className="text-sm font-medium text-slate-700 dark:text-slate-200">No scans yet</p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            Scan a suspicious message to see it appear here.
          </p>
          <Link to="/scan" className="btn-primary mt-4">
            Start a scan
          </Link>
        </div>
      ) : (
        <div className="space-y-3">
          {data.content.map((scan) => (
            <div
              key={scan.id}
              className="card flex flex-col gap-4 p-4 transition hover:border-brand-300 sm:flex-row sm:items-center sm:justify-between dark:hover:border-slate-700"
            >
              <div className="min-w-0 flex-1 space-y-1.5">
                <div className="flex flex-wrap items-center gap-2">
                  <VerdictBadge verdict={scan.verdict} />
                  <span className="text-xs font-semibold tabular-nums text-slate-700 dark:text-slate-200">
                    Score {scan.riskScore}/100
                  </span>
                  <span className="text-xs text-slate-500 dark:text-slate-400">
                    · {formatScamType(scan.scamType)}
                  </span>
                </div>
                <p className="truncate text-sm text-slate-700 dark:text-slate-300">
                  {scan.maskedText}
                </p>
                <p className="text-xs text-slate-400">{formatDateTime(scan.createdAt)}</p>
              </div>

              <div className="flex shrink-0 items-center gap-2">
                <Link to={`/results/${scan.id}`} state={{ scan }} className="btn-secondary py-2 text-xs">
                  <Eye className="h-3.5 w-3.5" />
                  View
                </Link>
                <button
                  onClick={() => handleDelete(scan.id)}
                  className="rounded-xl border border-slate-200 p-2 text-slate-500 transition hover:border-rose-200 hover:bg-rose-50 hover:text-rose-600 dark:border-slate-700 dark:hover:border-rose-900 dark:hover:bg-rose-950/40 dark:hover:text-rose-400"
                  aria-label="Delete scan"
                  title="Delete scan"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            </div>
          ))}

          {data.totalPages > 1 && (
            <div className="flex items-center justify-between pt-2 text-xs text-slate-500">
              <span>
                Page {data.page + 1} of {data.totalPages} ({data.totalElements} scans)
              </span>
              <div className="flex gap-2">
                <button
                  disabled={page === 0}
                  onClick={() => setPage((p) => p - 1)}
                  className="btn-secondary py-1.5 text-xs disabled:opacity-50"
                >
                  Previous
                </button>
                <button
                  disabled={page + 1 >= data.totalPages}
                  onClick={() => setPage((p) => p + 1)}
                  className="btn-secondary py-1.5 text-xs disabled:opacity-50"
                >
                  Next
                </button>
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
