import { PhoneCall, ExternalLink, ShieldCheck, AlertTriangle } from 'lucide-react';

const STEPS = [
  {
    title: '1. Call 1930 immediately',
    detail:
      'India’s National Cyber Crime Helpline operates 24×7. Fast reporting within the first few hours improves the chance of freezing stolen funds.',
  },
  {
    title: '2. File an official complaint at cybercrime.gov.in',
    detail:
      'Keep the transaction UTR/reference number, bank statement line, sender phone/UPI ID, and chat screenshots ready.',
  },
  {
    title: '3. Alert your bank / UPI app',
    detail:
      'Block compromised cards, disable suspicious UPI mandates, and change your banking passwords immediately using the official app.',
  },
  {
    title: '4. Preserve evidence (never delete chats yet)',
    detail:
      'Do not pay any "recovery fee" — scammers often pose as agents promising to get your money back.',
  },
];

const GOLDEN_RULES = [
  'You NEVER need to enter your UPI PIN or scan a QR code to receive money.',
  'Banks, police, CBI, and RBI never threaten "digital arrest" or ask you to move money to a safe account.',
  'Never click KYC, electricity-disconnect, or courier-customs links sent via SMS or WhatsApp.',
  'A payment screenshot can NEVER prove money arrived — always verify directly inside your bank/UPI app.',
];

export default function HelpPage() {
  return (
    <div className="mx-auto max-w-4xl space-y-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Help for Scam Victims (India)</h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Act quickly if you shared an OTP/PIN, clicked a phishing link, or lost money to fraud.
        </p>
      </div>

      {/* Primary Emergency Actions */}
      <div className="grid gap-4 sm:grid-cols-2">
        <div className="card border-rose-200 bg-rose-50 p-6 dark:border-rose-900/60 dark:bg-rose-950/30">
          <div className="flex items-center gap-3">
            <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-rose-600 text-white">
              <PhoneCall className="h-5 w-5" />
            </span>
            <div>
              <p className="text-xs font-medium uppercase tracking-wide text-rose-700 dark:text-rose-300">
                National Cyber Crime Helpline
              </p>
              <p className="text-2xl font-bold text-rose-900 dark:text-white">1930</p>
            </div>
          </div>
          <p className="mt-3 text-xs text-rose-800 dark:text-rose-200">
            Free 24×7 helpline for reporting financial cyber fraud across India.
          </p>
          <a
            href="tel:1930"
            className="mt-4 inline-flex items-center gap-2 rounded-xl bg-rose-600 px-4 py-2 text-xs font-semibold text-white transition hover:bg-rose-700"
          >
            <PhoneCall className="h-3.5 w-3.5" />
            Call 1930
          </a>
        </div>

        <div className="card border-brand-100 bg-brand-50 p-6 dark:border-indigo-900/60 dark:bg-indigo-950/30">
          <div className="flex items-center gap-3">
            <span className="flex h-11 w-11 items-center justify-center rounded-xl bg-brand-600 text-white">
              <ExternalLink className="h-5 w-5" />
            </span>
            <div>
              <p className="text-xs font-medium uppercase tracking-wide text-brand-700 dark:text-indigo-300">
                Official Government Portal
              </p>
              <p className="text-lg font-bold text-slate-900 dark:text-white">cybercrime.gov.in</p>
            </div>
          </div>
          <p className="mt-3 text-xs text-slate-700 dark:text-slate-300">
            Ministry of Home Affairs portal to lodge official online cybercrime complaints.
          </p>
          <a
            href="https://cybercrime.gov.in"
            target="_blank"
            rel="noopener noreferrer"
            className="btn-primary mt-4 py-2 text-xs"
          >
            <ExternalLink className="h-3.5 w-3.5" />
            Open cybercrime.gov.in
          </a>
        </div>
      </div>

      {/* Step-by-step response */}
      <section className="card space-y-4 p-6">
        <h2 className="flex items-center gap-2 text-base font-semibold">
          <AlertTriangle className="h-5 w-5 text-amber-500" />
          What to do right after a scam
        </h2>
        <div className="grid gap-4 sm:grid-cols-2">
          {STEPS.map((step) => (
            <div
              key={step.title}
              className="rounded-xl border border-slate-200 bg-slate-50 p-4 dark:border-slate-800 dark:bg-slate-950"
            >
              <h3 className="text-sm font-semibold">{step.title}</h3>
              <p className="mt-1.5 text-xs leading-relaxed text-slate-600 dark:text-slate-400">
                {step.detail}
              </p>
            </div>
          ))}
        </div>
      </section>

      {/* Golden Rules */}
      <section className="card space-y-3 p-6">
        <h2 className="flex items-center gap-2 text-base font-semibold">
          <ShieldCheck className="h-5 w-5 text-emerald-500" />
          4 Golden Safety Rules
        </h2>
        <ul className="space-y-2.5 text-sm text-slate-700 dark:text-slate-300">
          {GOLDEN_RULES.map((rule) => (
            <li key={rule} className="flex items-start gap-2.5">
              <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-emerald-500" />
              <span>{rule}</span>
            </li>
          ))}
        </ul>
      </section>
    </div>
  );
}
