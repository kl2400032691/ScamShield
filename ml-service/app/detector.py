"""Hybrid scam detector combining:
1. TF-IDF + Logistic Regression probability (trained on real UCI SMS Spam data)
2. Transparent keyword/regex rules (India-specific & global scams)
3. Static link analysis (never opens URLs)
"""

import re
from typing import Any

from app.link_analyzer import FLAG_DESCRIPTIONS, analyze_links
from app.rules import evaluate_rules
from app.schemas import AnalyzeResponse, RiskyPhrase

# Explicit safety-warning phrases often present in GENUINE bank OTP SMS messages.
SAFE_WARNING_PATTERN = re.compile(
    r"(?i)\b(?:do\s*not|don['’]t|never)\s+share\s+(?:this\s+|your\s+)?(?:otp|upi\s*pin|atm\s*pin|pin|cvv|password)\b"
)

SCAM_TYPE_NEXT_STEPS: dict[str, list[str]] = {
    "OTP_PIN_SCAM": [
        "Never share OTP, UPI PIN, ATM PIN, CVV, or passwords with anyone.",
        "Remember: you NEVER need to enter your UPI PIN to receive money.",
        "If you already shared it, freeze your card/UPI in your bank app and call 1930 immediately.",
    ],
    "KYC_PHISHING": [
        "Do not click any KYC link received by SMS or WhatsApp.",
        "Check your KYC status only inside your bank's official mobile app or branch.",
        "If you entered details or lost money, call 1930 or report at https://cybercrime.gov.in.",
    ],
    "LOTTERY_REWARD": [
        "Ignore unexpected lottery, KBC, or free-prize messages.",
        "Never pay a processing fee or tax upfront to claim any prize.",
        "Block and report the sender as spam in your messaging app.",
    ],
    "JOB_FEE_SCAM": [
        "Genuine employers do not charge registration or activation fees.",
        "Be cautious of Telegram/WhatsApp tasks promising high daily income.",
        "If you paid money, save screenshots of transactions and report via 1930 or https://cybercrime.gov.in.",
    ],
    "PAYMENT_FRAUD": [
        "Verify electricity, courier, or refund claims only on the official provider app or website.",
        "Do not call phone numbers sent inside threatening SMS messages.",
        "If money was debited, call 1930 immediately (faster reporting improves recovery chances).",
    ],
    "IMPERSONATION": [
        "Police, CBI, Customs, and RBI never conduct 'digital arrests' or ask you to transfer funds to a safe account.",
        "Disconnect the call or ignore the message and verify with a trusted family member.",
        "Report impersonation threats at https://cybercrime.gov.in or call 1930.",
    ],
    "SUSPICIOUS_LINK": [
        "Do not open shortened, IP-address, or lookalike links from unknown senders.",
        "Type the official website address manually in your browser instead of tapping the link.",
        "Report financial phishing attempts by calling 1930 or visiting https://cybercrime.gov.in.",
    ],
}

DEFAULT_SAFE_STEPS = [
    "No strong scam indicators were detected, but always stay cautious.",
    "Verify unexpected requests for money or personal info via an official channel.",
]


def _score_links(link_findings) -> tuple[int, list[RiskyPhrase], list[str]]:
    link_score = 0
    phrases: list[RiskyPhrase] = []
    reasons: list[str] = []

    for finding in link_findings:
        if finding.risk_level == "HIGH":
            link_score += 45
        elif finding.risk_level == "MEDIUM":
            link_score += 25
        else:
            link_score += 10

        main_flag = finding.flags[0]
        phrases.append(
            RiskyPhrase(
                phrase=finding.url,
                category="SUSPICIOUS_LINK",
                reason=FLAG_DESCRIPTIONS.get(main_flag, "Suspicious link pattern detected."),
            )
        )
        for flag in finding.flags:
            desc = FLAG_DESCRIPTIONS.get(flag)
            if desc and desc not in reasons:
                reasons.append(desc)

    return min(65, link_score), phrases, reasons


def _choose_scam_type(
    verdict: str,
    type_scores: dict[str, int],
    has_high_or_med_link: bool,
) -> str:
    if verdict == "SAFE":
        return "NONE"
    if type_scores:
        return max(type_scores, key=lambda k: type_scores[k])
    if has_high_or_med_link:
        return "SUSPICIOUS_LINK"
    return "UNKNOWN_SCAM"


def detect_language(text: str, hint: str | None) -> str:
    """Prefer the script actually present in the message over the UI hint."""
    if re.search(r"[\u0C00-\u0C7F]", text):
        return "te"
    if re.search(r"[\u0900-\u097F]", text):
        return "hi"
    normalized = (hint or "en").strip().lower()
    return normalized if normalized in {"en", "hi", "te"} else "en"


def analyze_message(
    text: str,
    model: Any,
    model_version: str,
    language: str = "en",
) -> AnalyzeResponse:
    """Analyze a single message and return a structured, explainable result."""
    clean_text = text.strip()

    # 1. ML model score (probability of spam from TF-IDF + Logistic Regression)
    ml_prob = float(model.predict_proba([clean_text])[0][1])
    ml_pct = round(ml_prob * 100)

    # 2. Rule engine (India-specific + global scam cues)
    base_rule_score, rule_phrases, type_scores = evaluate_rules(clean_text)

    # 3. Static link analysis (never opens URLs)
    link_findings = analyze_links(clean_text)
    link_score, link_phrases, link_reasons = _score_links(link_findings)
    has_high_or_med_link = any(f.risk_level in ("HIGH", "MEDIUM") for f in link_findings)

    # Combine rules + link findings into a single 0-100 rule_score
    rule_score = min(100, base_rule_score + link_score)

    # 4. Hybrid weighted risk score
    risk_score = round(0.35 * ml_pct + 0.65 * rule_score)

    # Safety floor: if a high-confidence rule/link fires (e.g. OTP ask or lookalike link),
    # don't let a low UCI spam probability drag the score down into SAFE.
    if rule_score >= 55:
        risk_score = max(risk_score, 68)
    elif rule_score >= 40:
        risk_score = max(risk_score, 48)
    elif has_high_or_med_link and any(f.risk_level == "HIGH" for f in link_findings):
        risk_score = max(risk_score, 58)

    # Genuine bank OTP safeguard: "Do NOT share OTP" with no links/threats shouldn't
    # get over-flagged just because the UCI spam model associates "OTP"/"login" with spam.
    if SAFE_WARNING_PATTERN.search(clean_text) and base_rule_score == 0 and not has_high_or_med_link:
        risk_score = min(risk_score, 28)

    risk_score = max(0, min(100, int(risk_score)))

    # 5. Verdict thresholds
    if risk_score >= 65:
        verdict = "LIKELY_SCAM"
    elif risk_score >= 35:
        verdict = "SUSPICIOUS"
    else:
        verdict = "SAFE"

    scam_type = _choose_scam_type(verdict, type_scores, has_high_or_med_link)

    # 6. Collect human-readable reasons (deduplicated)
    risky_phrases = rule_phrases + link_phrases
    reasons: list[str] = []
    for p in rule_phrases:
        if p.reason not in reasons:
            reasons.append(p.reason)
    for r in link_reasons:
        if r not in reasons:
            reasons.append(r)

    if ml_prob >= 0.65:
        reasons.append(
            f"Text pattern model rated this message similar to known spam ({ml_pct}% confidence)."
        )
    elif ml_prob >= 0.45 and verdict != "SAFE":
        reasons.append(
            f"Text pattern model noticed moderate similarity to known spam ({ml_pct}% confidence)."
        )

    if not reasons:
        reasons.append("No known scam phrases, risky links, or strong spam patterns were found.")

    # 7. Actionable next steps
    if verdict == "SAFE":
        next_steps = list(DEFAULT_SAFE_STEPS)
    else:
        next_steps = list(
            SCAM_TYPE_NEXT_STEPS.get(
                scam_type,
                [
                    "Do not click links, share OTP/PIN, or send money to unverified contacts.",
                    "Verify the message independently using an official app or helpline.",
                    "If you lost money or suspect fraud, call 1930 or report at https://cybercrime.gov.in.",
                ],
            )
        )

    return AnalyzeResponse(
        verdict=verdict,
        risk_score=risk_score,
        ml_score=round(ml_prob, 4),
        rule_score=rule_score,
        scam_type=scam_type,
        detected_language=detect_language(clean_text, language),
        risky_phrases=risky_phrases,
        reasons=reasons,
        next_steps=next_steps,
        link_findings=link_findings,
        model_version=model_version,
    )
