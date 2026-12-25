import { useState } from 'react';
import { Flag, CheckCircle2, X } from 'lucide-react';
import { api } from '../api/client';

/**
 * "This result was wrong" feedback panel for reporting misclassified scans.
 */
export default function FeedbackModal({ scanId, currentVerdict, onSubmitted, onClose }) {
  const [reportedVerdict, setReportedVerdict] = useState(
    currentVerdict === 'SAFE' ? 'LIKELY_SCAM' : 'SAFE'
  );
  const [comment, setComment] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [done, setDone] = useState(false);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setError('');
    try {
      await api.submitFeedback(scanId, {
        reportedVerdict,
        comment: comment.trim() || null,
      });
      setDone(true);
      onSubmitted?.();
    } catch (err) {
      setError(err.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-slate-950/60 p-4 backdrop-blur-sm">
      <div className="card w-full max-w-md p-6">
        <div className="mb-4 flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Flag className="h-5 w-5 text-amber-500" />
            <h3 className="text-base font-semibold">Report an incorrect result</h3>
          </div>
          <button
            onClick={onClose}
            className="rounded-lg p-1 text-slate-400 hover:bg-slate-100 hover:text-slate-700 dark:hover:bg-slate-800 dark:hover:text-slate-200"
            aria-label="Close"
          >
            <X className="h-5 w-5" />
          </button>
        </div>

        {done ? (
          <div className="space-y-4 py-3 text-center">
            <CheckCircle2 className="mx-auto h-10 w-10 text-emerald-500" />
            <p className="text-sm text-slate-600 dark:text-slate-300">
              Thanks! Your feedback was saved and will help improve ScamShield.
            </p>
            <button onClick={onClose} className="btn-primary w-full">
              Done
            </button>
          </div>
        ) : (
          <form onSubmit={handleSubmit} className="space-y-4">
            <div>
              <label className="mb-1.5 block text-xs font-medium text-slate-600 dark:text-slate-300">
                What do you think this message actually is?
              </label>
              <select
                value={reportedVerdict}
                onChange={(e) => setReportedVerdict(e.target.value)}
                className="input-field"
              >
                <option value="SAFE">Safe (false alarm)</option>
                <option value="SUSPICIOUS">Suspicious</option>
                <option value="LIKELY_SCAM">Likely Scam (missed scam)</option>
              </select>
            </div>

            <div>
              <label className="mb-1.5 block text-xs font-medium text-slate-600 dark:text-slate-300">
                Optional note (max 500 chars)
              </label>
              <textarea
                rows={3}
                maxLength={500}
                value={comment}
                onChange={(e) => setComment(e.target.value)}
                placeholder="Example: This was a genuine notice from my college office."
                className="input-field resize-none"
              />
            </div>

            {error && (
              <p className="rounded-lg bg-rose-50 px-3 py-2 text-xs text-rose-700 dark:bg-rose-950/50 dark:text-rose-300">
                {error}
              </p>
            )}

            <div className="flex gap-2">
              <button type="button" onClick={onClose} className="btn-secondary flex-1">
                Cancel
              </button>
              <button type="submit" disabled={submitting} className="btn-primary flex-1">
                {submitting ? 'Sending...' : 'Submit feedback'}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}
