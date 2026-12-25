import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  ResponsiveContainer,
  PieChart,
  Pie,
  Cell,
  Tooltip,
  BarChart,
  Bar,
  XAxis,
  YAxis,
  CartesianGrid,
  Legend,
} from 'recharts';
import { BarChart3 } from 'lucide-react';
import { api } from '../api/client';
import VerdictBadge from '../components/VerdictBadge';
import { VERDICT_META, formatDateTime, formatScamType } from '../utils/format';

export default function DashboardPage() {
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    api
      .getDashboardSummary()
      .then((res) => setSummary(res))
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, []);

  if (loading) {
    return (
      <div className="flex min-h-[40vh] items-center justify-center">
        <div className="h-8 w-8 animate-spin rounded-full border-4 border-brand-600 border-t-transparent" />
      </div>
    );
  }

  if (error || !summary) {
    return (
      <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300">
        {error || 'Could not load dashboard summary.'}
      </div>
    );
  }

  const verdictData = (summary.byVerdict || []).map((item) => ({
    name: VERDICT_META[item.verdict]?.label || item.verdict,
    value: item.count,
    color: VERDICT_META[item.verdict]?.barColor || '#6366f1',
  }));

  const scamTypeData = (summary.byScamType || []).map((item) => ({
    name: formatScamType(item.scamType),
    count: item.count,
  }));

  const likelyScamCount =
    summary.byVerdict?.find((v) => v.verdict === 'LIKELY_SCAM')?.count || 0;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Dashboard</h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Your personal scan statistics by verdict and scam type.
        </p>
      </div>

      {/* KPI Cards */}
      <div className="grid gap-4 sm:grid-cols-3">
        <div className="card p-5">
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
            Total Scans
          </p>
          <p className="mt-2 text-3xl font-bold tabular-nums">{summary.totalScans}</p>
        </div>
        <div className="card p-5">
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
            Likely Scams Flagged
          </p>
          <p className="mt-2 text-3xl font-bold tabular-nums text-rose-600 dark:text-rose-400">
            {likelyScamCount}
          </p>
        </div>
        <div className="card p-5">
          <p className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
            Average Risk Score
          </p>
          <p className="mt-2 text-3xl font-bold tabular-nums">
            {summary.averageRiskScore}
            <span className="text-sm font-normal text-slate-400"> / 100</span>
          </p>
        </div>
      </div>

      {summary.totalScans === 0 ? (
        <div className="card p-10 text-center">
          <BarChart3 className="mx-auto mb-3 h-10 w-10 text-slate-400" />
          <p className="text-sm font-medium">No chart data yet</p>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            Scan a few messages to visualize verdicts and scam categories.
          </p>
          <Link to="/scan" className="btn-primary mt-4">
            Scan your first message
          </Link>
        </div>
      ) : (
        <div className="grid gap-6 lg:grid-cols-2">
          {/* Scans by Verdict (Pie Chart) */}
          <div className="card p-6">
            <h2 className="mb-4 text-base font-semibold">Scans by Verdict</h2>
            <div className="h-72 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={verdictData}
                    dataKey="value"
                    nameKey="name"
                    cx="50%"
                    cy="50%"
                    innerRadius={55}
                    outerRadius={90}
                    paddingAngle={3}
                  >
                    {verdictData.map((entry) => (
                      <Cell key={entry.name} fill={entry.color} />
                    ))}
                  </Pie>
                  <Tooltip />
                  <Legend />
                </PieChart>
              </ResponsiveContainer>
            </div>
          </div>

          {/* Scans by Scam Type (Bar Chart) */}
          <div className="card p-6">
            <h2 className="mb-4 text-base font-semibold">Scans by Scam Type</h2>
            <div className="h-72 w-full">
              <ResponsiveContainer width="100%" height="100%">
                <BarChart data={scamTypeData} margin={{ top: 5, right: 16, left: 0, bottom: 20 }}>
                  <CartesianGrid strokeDasharray="3 3" opacity={0.25} />
                  <XAxis
                    dataKey="name"
                    tick={{ fontSize: 11 }}
                    interval={0}
                    angle={-20}
                    textAnchor="end"
                  />
                  <YAxis allowDecimals={false} tick={{ fontSize: 11 }} />
                  <Tooltip />
                  <Bar dataKey="count" name="Scans" fill="#4f46e5" radius={[6, 6, 0, 0]} />
                </BarChart>
              </ResponsiveContainer>
            </div>
          </div>
        </div>
      )}

      {/* Recent Scans */}
      {summary.recentScans && summary.recentScans.length > 0 && (
        <div className="card p-6">
          <div className="mb-4 flex items-center justify-between">
            <h2 className="text-base font-semibold">Recent Scans</h2>
            <Link to="/history" className="text-xs font-semibold text-brand-600 hover:underline dark:text-indigo-400">
              View all
            </Link>
          </div>
          <div className="divide-y divide-slate-100 dark:divide-slate-800">
            {summary.recentScans.map((item) => (
              <Link
                key={item.id}
                to={`/results/${item.id}`}
                className="flex flex-wrap items-center justify-between gap-3 py-3 text-sm transition hover:opacity-80"
              >
                <div className="min-w-0 flex-1 space-y-1">
                  <div className="flex flex-wrap items-center gap-2">
                    <VerdictBadge verdict={item.verdict} />
                    <span className="text-xs text-slate-500 dark:text-slate-400">
                      {formatScamType(item.scamType)} · Score {item.riskScore}
                    </span>
                  </div>
                  <p className="truncate text-slate-700 dark:text-slate-300">{item.previewText}</p>
                </div>
                <span className="text-xs text-slate-400">{formatDateTime(item.createdAt)}</span>
              </Link>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
