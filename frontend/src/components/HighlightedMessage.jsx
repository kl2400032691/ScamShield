/**
 * Renders PII-masked message text with detected risky phrases highlighted safely.
 *
 * Security note:
 * - React escapes all text nodes, so XSS payloads inside a scanned SMS cannot execute.
 * - Suspicious URLs are rendered as highlighted <span> elements, NEVER clickable <a> links.
 */

function escapeRegExp(str) {
  return str.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

export default function HighlightedMessage({ text = '', riskyPhrases = [] }) {
  const uniquePhrases = [...new Set(riskyPhrases.map((p) => p.phrase).filter(Boolean))];
  if (!text || uniquePhrases.length === 0) {
    return (
      <p className="whitespace-pre-wrap break-words rounded-xl bg-slate-50 p-4 text-sm leading-relaxed text-slate-800 dark:bg-slate-950 dark:text-slate-200">
        {text}
      </p>
    );
  }

  // Highlight longer phrases first so "KYC expired" matches before shorter fragments.
  const sorted = uniquePhrases.sort((a, b) => b.length - a.length);
  const pattern = new RegExp(`(${sorted.map(escapeRegExp).join('|')})`, 'gi');
  const reasonMap = new Map(
    riskyPhrases.map((p) => [p.phrase.toLowerCase(), `${p.category}: ${p.reason}`])
  );

  const parts = text.split(pattern);

  return (
    <p className="whitespace-pre-wrap break-words rounded-xl bg-slate-50 p-4 text-sm leading-relaxed text-slate-800 dark:bg-slate-950 dark:text-slate-200">
      {parts.map((part, idx) => {
        const tooltip = reasonMap.get(part.toLowerCase());
        if (tooltip) {
          return (
            <mark
              key={idx}
              title={tooltip}
              className="rounded bg-rose-200/80 px-1 py-0.5 font-medium text-rose-950 dark:bg-rose-900/60 dark:text-rose-100"
            >
              {part}
            </mark>
          );
        }
        return <span key={idx}>{part}</span>;
      })}
    </p>
  );
}
