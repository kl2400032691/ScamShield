import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search, ShieldCheck, Lock } from 'lucide-react';
import { api } from '../api/client';
import DisclaimerBanner from '../components/DisclaimerBanner';

const SAMPLE_MESSAGES = [
  {
    label: 'Fake KYC SMS',
    text: 'URGENT! Your SBI KYC expired today. Update immediately at http://bit.ly/sbi-kyc-demo or call 9876543210 before account is blocked.',
  },
  {
    label: 'UPI PIN Cashback Trap',
    text: 'Congratulations! You received Rs 5000 cashback. Approve collect request and enter your UPI PIN to receive money on scammer@okaxis.',
  },
  {
    label: 'Genuine Bank OTP',
    text: '482910 is your OTP for login. It is valid for 10 minutes. Do NOT share this OTP with anyone including bank staff.',
  },
];

export default function ScanPage() {
  const navigate = useNavigate();
  const [message, setMessage] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const trimmedLen = message.trim().length;
  const canSubmit = trimmedLen >= 5 && trimmedLen <= 2000 && !submitting;

  const handleScreenshot = async (e) => {
    const input = e.target;
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    if (file.size > 5 * 1024 * 1024) {
      setError('Screenshot is larger than 5 MB.');
      return;
    }

    setSubmitting(true);
    setError('');
    try {
      const result = await api.scanScreenshot(file);
      navigate(`/results/${result.id}`, { state: { scan: result } });
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleAnalyze = async (e) => {
    e.preventDefault();
    if (!canSubmit) return;

    setSubmitting(true);
    setError('');
    try {
      const result = await api.createScan(message.trim(), 'en');
      navigate(`/results/${result.id}`, { state: { scan: result } });
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-3xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Scan a Message</h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Paste an SMS, WhatsApp, or email message to check for common scam signals and risky links.
        </p>
      </div>

      <form onSubmit={handleAnalyze} className="card space-y-5 p-6">
        <div>
          <div className="mb-2 flex items-center justify-between">
            <label htmlFor="scan-message" className="text-sm font-medium">
              Message text
            </label>
            <span
              className={`text-xs tabular-nums ${
                trimmedLen > 2000 ? 'text-rose-600' : 'text-slate-400'
              }`}
            >
              {message.length} / 2000
            </span>
          </div>
          <textarea
            id="scan-message"
            rows={6}
            value={message}
            onChange={(e) => setMessage(e.target.value)}
            maxLength={2000}
            placeholder="Paste the suspicious message here (5 to 2000 characters)..."
            className="input-field resize-y text-sm leading-relaxed"
          />
        </div>

        <div>
          <label htmlFor="scan-screenshot" className="mb-2 block text-sm font-medium">
            Or upload a screenshot (PNG, JPEG or WebP, up to 5 MB)
          </label>
          <input
            id="scan-screenshot"
            type="file"
            accept="image/png,image/jpeg,image/webp"
            onChange={handleScreenshot}
            disabled={submitting}
            className="block w-full text-sm"
          />
          {submitting && <p className="mt-2 text-xs text-slate-500">Analyzing...</p>}
        </div>

        {/* One-click sample chips for quick testing & interviews */}
        <div className="space-y-2">
          <p className="text-xs font-medium text-slate-500 dark:text-slate-400">
            Try an example:
          </p>
          <div className="flex flex-wrap gap-2">
            {SAMPLE_MESSAGES.map((sample) => (
              <button
                key={sample.label}
                type="button"
                onClick={() => { setMessage(sample.text); setError(''); }}
                className="rounded-full border border-slate-200 bg-slate-50 px-3 py-1.5 text-xs font-medium text-slate-700 transition hover:border-brand-500 hover:bg-brand-50 hover:text-brand-700 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-300 dark:hover:border-brand-500 dark:hover:bg-brand-600/20"
              >
                {sample.label}
              </button>
            ))}
          </div>
        </div>

        <div className="flex items-start gap-2.5 rounded-xl bg-slate-50 px-3.5 py-2.5 text-xs text-slate-600 dark:bg-slate-950 dark:text-slate-400">
          <Lock className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600 dark:text-emerald-400" />
          <p>
            <strong>Privacy first:</strong> Indian phone numbers, bank account numbers, and UPI IDs are masked automatically before storage. Links are never opened.
          </p>
        </div>

        {error && (
          <div className="rounded-xl border border-rose-200 bg-rose-50 px-4 py-3 text-sm text-rose-700 dark:border-rose-900/60 dark:bg-rose-950/40 dark:text-rose-300">
            {error}
          </div>
        )}

        <div className="flex flex-col gap-3 sm:flex-row sm:items-center sm:justify-between">
          <span className="flex items-center gap-1.5 text-xs text-slate-500 dark:text-slate-400">
            <ShieldCheck className="h-4 w-4 text-brand-600 dark:text-indigo-400" />
            Hybrid ML + Rules + Static Link Check
          </span>
          <button type="submit" disabled={!canSubmit} className="btn-primary sm:w-auto">
            <Search className="h-4 w-4" />
            {submitting ? 'Analyzing...' : 'Analyze Message'}
          </button>
        </div>
      </form>

      <DisclaimerBanner />
    </div>
  );
}
