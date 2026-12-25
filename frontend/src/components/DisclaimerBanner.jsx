import { Info } from 'lucide-react';

export default function DisclaimerBanner({ text }) {
  return (
    <div className="flex items-start gap-3 rounded-xl border border-amber-200 bg-amber-50 px-4 py-3 text-xs text-amber-900 dark:border-amber-900/60 dark:bg-amber-950/30 dark:text-amber-200">
      <Info className="mt-0.5 h-4 w-4 shrink-0 text-amber-600 dark:text-amber-400" />
      <p>
        <strong>Estimate only:</strong>{' '}
        {text ||
          'ScamShield results are automated estimates and may be wrong. Always verify directly with the official organization.'}
      </p>
    </div>
  );
}
