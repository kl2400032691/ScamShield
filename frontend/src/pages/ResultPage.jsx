import { useEffect, useState } from 'react';
import { Link, useLocation, useNavigate, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  Flag,
  Link2Off,
  CheckCircle2,
  AlertCircle,
  Sparkles,
  Trash2,
  ShieldAlert,
} from 'lucide-react';
import { api } from '../api/client';
import VerdictBadge from '../components/VerdictBadge';
import RiskMeter from '../components/RiskMeter';
import HighlightedMessage from '../components/HighlightedMessage';
import DisclaimerBanner from '../components/DisclaimerBanner';
import FeedbackModal from '../components/FeedbackModal';
import { formatDateTime, formatScamType } from '../utils/format';

export default function ResultPage() {
  const { scanId } = useParams();
  const location = useLocation();
  const navigate = useNavigate();

  const [scan, setScan] = useState(location.state?.scan || null);
  const [loading, setLoading] = useState(!location.state?.scan);
  const [error, setError] = useState('');
  const [showFeedback, setShowFeedback] = useState(false);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    if (scan && scan.id === scanId) return;
    setLoading(true);
    setError('');
    api
      .getScan(scanId)
      .then((data) => setScan(data))
      .catch((err) => setError(err.message))
      .finally(() => setLoading(false));
  }, [scanId, scan]);

  const handleDelete = async () => {
    if (!window.confirm('Delete this scan from your history permanently?')) return;
    setDeleting(true);
    try {
      await api.deleteScan(scanId);
      navigate('/history', { replace: true });
    } catch (err) {
      setError(err.message);
      setDeleting(false);
    }
  };

  if (loading) {
    return (
      <div className="flex min-h-[40vh] items-center justify-center">
        <div className="h-8 w-8 animate-spin rounded-full border-4 border-brand-600 border-t-transparent" />
      </div>
    );
  }

  if (error || !scan) {
    return (
      <div className="card mx-auto max-w-xl space-y-4 p-8 text-center">
        <AlertCircle className="mx-auto h-10 w-10 text-rose-500" />
        <p className="text-sm text-slate-600 dark:text-slate-300">
          {error || 'Scan result could not be found.'}
        </p>
        <Link to="/scan" className="btn-primary">
          Scan a message
        </Link>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl space-y-6">
      {scan.screenshotWarning && (
        <p className="rounded-xl border border-amber-300 bg-amber-50 px-4 py-3 text-sm text-amber-800 dark:bg-amber-950/40 dark:text-amber-200">
          {scan.screenshotWarning}
        </p>
      )}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <Link
          to="/history"
          className="inline-flex items-center gap-1.5 text-sm font-medium text-slate-600 hover:text-slate-900 dark:text-slate-300 dark:hover:text-white"
        >
          <ArrowLeft className="h-4 w-4" />
          Back to History
        </Link>

        <div className="flex items-center gap-2">
          <button
            onClick={() => setShowFeedback(true)}
            disabled={scan.feedbackSubmitted}
            className="btn-secondary text-xs disabled:opacity-60"
          >
            <Flag className="h-3.5 w-3.5 text-amber-500" />
            {scan.feedbackSubmitted ? 'Feedback submitted' : 'This result was wrong'}
          </button>
          <button
            onClick={handleDelete}
            disabled={deleting}
            className="inline-flex items-center gap-1.5 rounded-xl border border-rose-200 px-3 py-2 text-xs font-medium text-rose-700 transition hover:bg-rose-50 dark:border-rose-900/60 dark:text-rose-300 dark:hover:bg-rose-950/40"
          >
            <Trash2 className="h-3.5 w-3.5" />
            Delete
          </button>
        </div>
      </div>

      {/* Verdict Summary Card */}
      <section className="card space-y-6 p-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-2">
            <VerdictBadge verdict={scan.verdict} size="lg" />
            <h1 className="text-xl font-bold sm:text-2xl">
              {scan.verdict === 'SAFE'
                ? 'No strong scam indicators found'
                : `Possible ${formatScamType(scan.scamType)}`}
            </h1>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Scanned {formatDateTime(scan.createdAt)} · Model: <code>{scan.modelVersion}</code>
              {scan.piiMaskedCount > 0 && ` · ${scan.piiMaskedCount} sensitive item(s) masked`}
            </p>
          </div>
          <Link to="/scan" className="btn-primary text-xs">
            Scan another
          </Link>
        </div>

        <RiskMeter score={scan.riskScore} verdict={scan.verdict} />

        <div className="grid gap-3 sm:grid-cols-2">
          <div className="rounded-xl bg-slate-50 p-3.5 dark:bg-slate-950">
            <p className="text-xs text-slate-500 dark:text-slate-400">ML Spam Model Score</p>
            <p className="mt-1 text-lg font-semibold tabular-nums">
              {Math.round(scan.mlScore * 100)}%
            </p>
          </div>
          <div className="rounded-xl bg-slate-50 p-3.5 dark:bg-slate-950">
            <p className="text-xs text-slate-500 dark:text-slate-400">Rule &amp; Link Risk Score</p>
            <p className="mt-1 text-lg font-semibold tabular-nums">{scan.ruleScore} / 100</p>
          </div>
        </div>
      </section>

      {/* Highlighted Masked Message */}
      <section className="card space-y-3 p-6">
        <div className="flex items-center justify-between">
          <h2 className="text-base font-semibold">Analyzed Message (PII Masked)</h2>
          <span className="text-xs text-slate-500 dark:text-slate-400">
            {scan.riskyPhrases?.length || 0} phrase(s) highlighted
          </span>
        </div>
        <HighlightedMessage text={scan.maskedText} riskyPhrases={scan.riskyPhrases} />
      </section>

      {/* Reasons & Next Steps */}
      <div className="grid gap-6 md:grid-cols-2">
        <section className="card space-y-3 p-6">
          <h2 className="text-base font-semibold">Why we flagged this</h2>
          <ul className="space-y-2.5 text-sm text-slate-700 dark:text-slate-300">
            {(scan.reasons || []).map((reason, idx) => (
              <li key={idx} className="flex items-start gap-2.5">
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-amber-500" />
                <span>{reason}</span>
              </li>
            ))}
          </ul>
        </section>

        <section className="card space-y-3 p-6">
          <h2 className="text-base font-semibold">What to do next</h2>
          <ul className="space-y-2.5 text-sm text-slate-700 dark:text-slate-300">
            {(scan.nextSteps || []).map((step, idx) => (
              <li key={idx} className="flex items-start gap-2.5">
                <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0 text-emerald-500" />
                <span>{step}</span>
              </li>
            ))}
          </ul>
        </section>
      </div>

      {/* Static Link Findings (never clickable!) */}
      {scan.linkFindings && scan.linkFindings.length > 0 && (
        <section className="card space-y-3 p-6">
          <div className="flex items-center gap-2">
            <Link2Off className="h-5 w-5 text-rose-500" />
            <h2 className="text-base font-semibold">Suspicious Links Detected (Not Opened)</h2>
          </div>
          <p className="text-xs text-slate-500 dark:text-slate-400">
            For your safety, links are shown as plain text only and were never visited by ScamShield.
          </p>
          <div className="space-y-2.5">
            {scan.linkFindings.map((link, idx) => (
              <div
                key={idx}
                className="rounded-xl border border-slate-200 bg-slate-50 p-3.5 dark:border-slate-800 dark:bg-slate-950"
              >
                <p className="break-all font-mono text-xs text-slate-800 dark:text-slate-200">
                  {link.url}
                </p>
                <div className="mt-2 flex flex-wrap gap-1.5">
                  <span className="rounded-full bg-rose-100 px-2 py-0.5 text-[11px] font-semibold text-rose-800 dark:bg-rose-950/60 dark:text-rose-300">
                    {link.riskLevel} RISK
                  </span>
                  {(link.flags || []).map((flag) => (
                    <span
                      key={flag}
                      className="rounded-full border border-slate-200 bg-white px-2 py-0.5 text-[11px] font-medium text-slate-600 dark:border-slate-700 dark:bg-slate-900 dark:text-slate-300"
                    >
                      {flag.replaceAll('_', ' ')}
                    </span>
                  ))}
                </div>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* Optional Gemini Friendly Explanation */}
      {scan.aiExplanation && (
        <section className="card border-indigo-200 bg-indigo-50/60 p-6 dark:border-indigo-900/50 dark:bg-indigo-950/20">
          <div className="mb-2 flex items-center gap-2 text-indigo-800 dark:text-indigo-300">
            <Sparkles className="h-4 w-4" />
            <h2 className="text-sm font-semibold">Friendly Explanation (Optional Gemini AI)</h2>
          </div>
          <p className="text-sm leading-relaxed text-slate-700 dark:text-slate-200">
            {scan.aiExplanation}
          </p>
        </section>
      )}

      {/* Victim Help Quick Callout */}
      {scan.verdict !== 'SAFE' && (
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-900 dark:border-rose-900/60 dark:bg-rose-950/30 dark:text-rose-200">
          <div className="flex items-center gap-2.5">
            <ShieldAlert className="h-5 w-5 shrink-0 text-rose-600 dark:text-rose-400" />
            <span>
              Lost money in India? Call <strong>1930</strong> immediately or report at{' '}
              <strong>cybercrime.gov.in</strong>.
            </span>
          </div>
          <Link to="/help" className="text-xs font-semibold underline">
            Open Help Panel
          </Link>
        </div>
      )}

      <DisclaimerBanner text={scan.disclaimer} />

      {showFeedback && (
        <FeedbackModal
          scanId={scan.id}
          currentVerdict={scan.verdict}
          onSubmitted={() => setScan((prev) => ({ ...prev, feedbackSubmitted: true }))}
          onClose={() => setShowFeedback(false)}
        />
      )}
    </div>
  );
}
