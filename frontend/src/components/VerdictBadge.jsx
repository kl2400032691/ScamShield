import { ShieldAlert, ShieldCheck, AlertTriangle } from 'lucide-react';
import { VERDICT_META } from '../utils/format';

export default function VerdictBadge({ verdict, size = 'sm' }) {
  const meta = VERDICT_META[verdict] || VERDICT_META.SUSPICIOUS;
  const Icon =
    verdict === 'SAFE'
      ? ShieldCheck
      : verdict === 'LIKELY_SCAM'
        ? ShieldAlert
        : AlertTriangle;

  const sizeClass =
    size === 'lg' ? 'px-4 py-1.5 text-sm font-semibold gap-2' : 'px-2.5 py-1 text-xs font-semibold gap-1.5';

  return (
    <span className={`inline-flex items-center rounded-full border ${meta.badgeClass} ${sizeClass}`}>
      <Icon className={size === 'lg' ? 'h-4 w-4' : 'h-3.5 w-3.5'} />
      {meta.label}
    </span>
  );
}
