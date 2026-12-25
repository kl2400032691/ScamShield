import { VERDICT_META } from '../utils/format';

/**
 * Simple horizontal + numeric risk meter (0-100).
 * Accessible and easy to read on both mobile and desktop screens.
 */
export default function RiskMeter({ score = 0, verdict = 'SAFE' }) {
  const clamped = Math.max(0, Math.min(100, Math.round(score)));
  const meta = VERDICT_META[verdict] || VERDICT_META.SUSPICIOUS;

  return (
    <div className="space-y-2">
      <div className="flex items-end justify-between">
        <span className="text-xs font-medium uppercase tracking-wide text-slate-500 dark:text-slate-400">
          Risk Score
        </span>
        <span className={`text-3xl font-bold tabular-nums ${meta.ringClass}`}>
          {clamped}
          <span className="text-sm font-normal text-slate-400"> / 100</span>
        </span>
      </div>
      <div className="h-3 w-full overflow-hidden rounded-full bg-slate-200 dark:bg-slate-800">
        <div
          className="h-full rounded-full transition-all duration-500"
          style={{ width: `${clamped}%`, backgroundColor: meta.barColor }}
          role="progressbar"
          aria-valuenow={clamped}
          aria-valuemin={0}
          aria-valuemax={100}
        />
      </div>
      <div className="flex justify-between text-[11px] text-slate-400">
        <span>0 Safe</span>
        <span>35 Suspicious</span>
        <span>65+ Likely Scam</span>
      </div>
    </div>
  );
}
