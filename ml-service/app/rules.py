"""Transparent keyword and regex rules for Indian and global scam patterns.

Why keep rules alongside ML?
- The public UCI SMS Spam Collection is English-only and from 2011, so it has
  never seen modern Indian scam wording like "KYC expired", "UPI PIN to receive",
  "electricity power disconnected tonight", or "digital arrest".
- Rules are also directly explainable: we can highlight the exact phrase that
  triggered a warning and show a clear reason in plain English.
"""

from dataclasses import dataclass
import re

from app.schemas import RiskyPhrase


@dataclass(frozen=True)
class ScamRule:
    category: str
    pattern: re.Pattern[str]
    weight: int
    reason: str
    scam_type: str
    # Optional negative context: skip match if text right before it looks like a safety warning.
    skip_if_negated: bool = False


# Detects genuine bank safety disclaimers like "do NOT share OTP" or
# "Never share your UPI PIN, ATM PIN, or CVV".
NEGATION_PREFIX = re.compile(
    r"(?i)(?:do\s*not|don['’]t|never|avoid|no\s+one\s+will\s+ask\s+you\s+to)\s+(?:ever\s+)?share\b|(?:\b(?:do\s*not|don['’]t|never)\b[^.!\n]{0,55}$)"
)

RULES: list[ScamRule] = [
    # --- OTP / PIN / CVV Requests (high severity) ---
    ScamRule(
        category="OTP_PIN",
        pattern=re.compile(
            r"(?i)\b(?:share|send|tell|provide|enter|forward|reply\s+with)\b[^.\n]{0,40}\b(?:otp|upi\s*pin|mpin|atm\s*pin|pin|cvv|password)\b"
        ),
        weight=55,
        reason="Asks you to share or enter an OTP, PIN, CVV, or password.",
        scam_type="OTP_PIN_SCAM",
        skip_if_negated=True,
    ),
    ScamRule(
        category="OTP_PIN",
        pattern=re.compile(r"(?i)\b(?:upi\s*pin|pin)\s+to\s+receive\b|\bapprove\b[^.\n]{0,25}\bcollect\s+request\b"),
        weight=60,
        reason="Real payments never require your UPI PIN or collect approval to receive money.",
        scam_type="OTP_PIN_SCAM",
    ),
    ScamRule(
        category="OTP_PIN",
        pattern=re.compile(r"(?i)\b(?:card\s+number|expiry\s+date|cvv)\b"),
        weight=40,
        reason="Requests sensitive card details that banks never ask for over SMS.",
        scam_type="OTP_PIN_SCAM",
        skip_if_negated=True,
    ),
    # --- KYC / Account Suspension Threats ---
    ScamRule(
        category="KYC_THREAT",
        pattern=re.compile(
            r"(?i)\b(?:kyc\s+(?:expired|pending|update|verification|verify|incomplete)|update\s+(?:your\s+)?(?:pan\s+)?kyc|complete\s+kyc)\b"
        ),
        weight=45,
        reason="Banks do not ask customers to update KYC through random SMS links.",
        scam_type="KYC_PHISHING",
    ),
    ScamRule(
        category="KYC_THREAT",
        pattern=re.compile(
            r"(?i)\b(?:account|wallet|sim|card)\s+(?:will\s+be\s+|is\s+|has\s+been\s+)?(?:blocked|suspended|frozen|deactivated|closed)\b|\bwill\s+freeze\b"
        ),
        weight=35,
        reason="Threatens account, wallet, or SIM suspension to scare you into acting fast.",
        scam_type="KYC_PHISHING",
    ),
    # --- Urgency Pressure ---
    ScamRule(
        category="URGENCY",
        pattern=re.compile(
            r"(?i)\b(?:urgent|immediately|act\s+now|within\s+\d+\s*(?:hour|hours|hrs|minute|minutes|mins)|today\s+only|tonight|last\s+chance|final\s+warning|right\s+now)\b"
        ),
        weight=18,
        reason="Creates strong urgency so you act before verifying.",
        scam_type="NONE",  # Urgency boosts score; usually pairs with a specific scam type.
    ),
    # --- Lottery / Prize / Reward Scams ---
    ScamRule(
        category="LOTTERY_REWARD",
        pattern=re.compile(
            r"(?i)\b(?:congratulations|lucky\s+(?:draw|winner)|jackpot|lottery|kbc|spin\s+and\s+win|you\s+(?:have\s+)?won|free\s+iphone|winner\s+alert)\b"
        ),
        weight=40,
        reason="Promises unexpected lottery winnings, prizes, or free high-value gifts.",
        scam_type="LOTTERY_REWARD",
    ),
    ScamRule(
        category="LOTTERY_REWARD",
        pattern=re.compile(
            r"(?i)\bclaim\s+(?:your\s+)?(?:prize|reward|cashback|bonus|gift)\b|\bcashback\s+reward\b"
        ),
        weight=30,
        reason="Pushes you to claim a prize or cashback reward, a common phishing hook.",
        scam_type="LOTTERY_REWARD",
    ),
    # --- Job / Task / Advance Fee Scams ---
    ScamRule(
        category="JOB_FEE",
        pattern=re.compile(
            r"(?i)\b(?:work\s+from\s+home|part[\s-]time\s+job|online\s+task\s+job|earn\s+(?:rs\.?|inr|₹)?\s*\d+[\d,]*\s*(?:to\s*(?:rs\.?|inr|₹)?\s*\d+[\d,]*)?\s*(?:daily|per\s+day)|guaranteed\s+income|daily\s+commission)\b"
        ),
        weight=42,
        reason="Unrealistic work-from-home or daily-task income offers are classic job scams.",
        scam_type="JOB_FEE_SCAM",
    ),
    ScamRule(
        category="JOB_FEE",
        pattern=re.compile(
            r"(?i)\b(?:registration|processing|activation|refundable|advance)\s+fee\b"
        ),
        weight=42,
        reason="Asking for an upfront fee to get a job or prize is a major scam indicator.",
        scam_type="JOB_FEE_SCAM",
    ),
    ScamRule(
        category="JOB_FEE",
        pattern=re.compile(r"(?i)\btelegram\s+hr\b|\bliking\s+youtube\s+videos\b"),
        weight=40,
        reason="Recruiting via Telegram/WhatsApp for simple paid tasks is a known fraud pattern.",
        scam_type="JOB_FEE_SCAM",
    ),
    # --- Payment / Utility / Courier Fraud ---
    ScamRule(
        category="PAYMENT_FRAUD",
        pattern=re.compile(
            r"(?i)\b(?:electricity|power)\s+(?:power\s+)?(?:will\s+be\s+)?disconnect(?:ed)?\b|\bbill\s+was\s+not\s+updated\b"
        ),
        weight=50,
        reason="Utility disconnection threats are a very common Indian SMS scam.",
        scam_type="PAYMENT_FRAUD",
    ),
    ScamRule(
        category="PAYMENT_FRAUD",
        pattern=re.compile(
            r"(?i)\b(?:parcel\s+is\s+held|held\s+at\s+customs|unpaid\s+fee|customs\s+duty|instant\s+refund)\b"
        ),
        weight=45,
        reason="Fake courier/customs fees or instant-refund lures aim to steal card/UPI money.",
        scam_type="PAYMENT_FRAUD",
    ),
    # --- Authority / Digital Arrest Impersonation ---
    ScamRule(
        category="IMPERSONATION",
        pattern=re.compile(
            r"(?i)\b(?:digital\s+arrest|cyber\s+police|cbi|illegal\s+items|safe\s+verification\s+account|avoid\s+legal\s+action)\b"
        ),
        weight=55,
        reason="Impersonates police, CBI, or RBI to frighten victims into transferring money.",
        scam_type="IMPERSONATION",
    ),
    ScamRule(
        category="IMPERSONATION",
        pattern=re.compile(r"(?i)\b(?:rbi\s+alert|suspicious\s+funds\s+detected)\b"),
        weight=45,
        reason="RBI never messages individuals asking them to move money.",
        scam_type="IMPERSONATION",
    ),
    # --- Hindi cues (Devanagari). The English model never saw these phrases. ---
    ScamRule(
        category="KYC_THREAT",
        pattern=re.compile(r"के\s*वाई\s*सी|केवाईसी|के\.?\s*वाई\.?\s*सी"),
        weight=45,
        reason="Banks do not ask customers to update KYC through random SMS links.",
        scam_type="KYC_PHISHING",
    ),
    ScamRule(
        category="OTP_PIN",
        pattern=re.compile(r"(?:यूपीआई|यूपी\s*आई)\s*पिन|ओटीपी\s*(?:भेज|साझा|बता)"),
        weight=55,
        reason="Asks you to share or enter an OTP, PIN, CVV, or password.",
        scam_type="OTP_PIN_SCAM",
    ),
    ScamRule(
        category="URGENCY",
        pattern=re.compile(r"तुरंत|अभी\s*करें|अंतिम\s*चेतावनी|आज\s*ही"),
        weight=18,
        reason="Creates strong urgency so you act before verifying.",
        scam_type="NONE",
    ),
    ScamRule(
        category="LOTTERY_REWARD",
        pattern=re.compile(r"लॉटरी|इनाम\s*जीत|बधाई\s*हो"),
        weight=40,
        reason="Promises unexpected lottery winnings, prizes, or free high-value gifts.",
        scam_type="LOTTERY_REWARD",
    ),
    # --- Telugu cues. ---
    ScamRule(
        category="KYC_THREAT",
        pattern=re.compile(r"కేవైసీ|కే\s*వై\s*సీ"),
        weight=45,
        reason="Banks do not ask customers to update KYC through random SMS links.",
        scam_type="KYC_PHISHING",
    ),
    ScamRule(
        category="OTP_PIN",
        pattern=re.compile(r"యూపీఐ\s*పిన్|ఓటీపీ"),
        weight=55,
        reason="Asks you to share or enter an OTP, PIN, CVV, or password.",
        scam_type="OTP_PIN_SCAM",
    ),
    ScamRule(
        category="URGENCY",
        pattern=re.compile(r"అత్యవసరం|వెంటనే"),
        weight=18,
        reason="Creates strong urgency so you act before verifying.",
        scam_type="NONE",
    ),
]


def evaluate_rules(text: str) -> tuple[int, list[RiskyPhrase], dict[str, int]]:
    """Run all rules against text.

    Returns:
        (rule_score 0-100, list of RiskyPhrase highlights, score_by_scam_type)
    """
    total_weight = 0
    phrases: list[RiskyPhrase] = []
    seen_phrases: set[str] = set()
    type_scores: dict[str, int] = {}

    for rule in RULES:
        matched_this_rule = False
        for match in rule.pattern.finditer(text):
            if rule.skip_if_negated:
                raw_prefix = text[max(0, match.start() - 60) : match.start()]
                # Stay inside the same sentence so an earlier warning doesn't
                # mask a real scam request in the next sentence.
                sentence_prefix = re.split(r"[.!\n]", raw_prefix)[-1]
                if NEGATION_PREFIX.search(sentence_prefix):
                    continue

            snippet = match.group(0).strip()
            key = snippet.lower()
            if key not in seen_phrases:
                seen_phrases.add(key)
                phrases.append(
                    RiskyPhrase(
                        phrase=snippet,
                        category=rule.category,
                        reason=rule.reason,
                    )
                )

            # Charge each rule's weight once per message so repeating a word
            # doesn't artificially blow past 100.
            if not matched_this_rule:
                total_weight += rule.weight
                if rule.scam_type != "NONE":
                    type_scores[rule.scam_type] = type_scores.get(rule.scam_type, 0) + rule.weight
                matched_this_rule = True

    return min(100, total_weight), phrases, type_scores
