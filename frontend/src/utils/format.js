/**
 * Shared formatting helpers for verdicts, scam types, and timestamps.
 */

export const VERDICT_META = {
  SAFE: {
    label: 'Safe',
    badgeClass:
      'bg-emerald-100 text-emerald-800 border-emerald-200 dark:bg-emerald-950/60 dark:text-emerald-300 dark:border-emerald-800',
    barColor: '#10b981',
    ringClass: 'text-emerald-600 dark:text-emerald-400',
  },
  SUSPICIOUS: {
    label: 'Suspicious',
    badgeClass:
      'bg-amber-100 text-amber-800 border-amber-200 dark:bg-amber-950/60 dark:text-amber-300 dark:border-amber-800',
    barColor: '#f59e0b',
    ringClass: 'text-amber-600 dark:text-amber-400',
  },
  LIKELY_SCAM: {
    label: 'Likely Scam',
    badgeClass:
      'bg-rose-100 text-rose-800 border-rose-200 dark:bg-rose-950/60 dark:text-rose-300 dark:border-rose-800',
    barColor: '#f43f5e',
    ringClass: 'text-rose-600 dark:text-rose-400',
  },
};

export const SCAM_TYPE_LABELS = {
  NONE: 'None detected',
  OTP_PIN_SCAM: 'OTP / UPI PIN Scam',
  KYC_PHISHING: 'KYC Phishing',
  LOTTERY_REWARD: 'Lottery / Reward Scam',
  JOB_FEE_SCAM: 'Job / Task Fee Scam',
  PAYMENT_FRAUD: 'Payment / Bill Fraud',
  IMPERSONATION: 'Authority Impersonation',
  SUSPICIOUS_LINK: 'Suspicious Link',
  UNKNOWN_SCAM: 'Unknown Suspicious Pattern',
};

export function formatScamType(code) {
  return SCAM_TYPE_LABELS[code] || code?.replaceAll('_', ' ') || 'Unknown';
}

export function formatDateTime(isoString) {
  if (!isoString) return '';
  try {
    return new Date(isoString).toLocaleString(undefined, {
      dateStyle: 'medium',
      timeStyle: 'short',
    });
  } catch {
    return isoString;
  }
}
