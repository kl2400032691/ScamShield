"""Static URL analysis for ScamShield.

SECURITY RULE:
This module NEVER opens, pings, resolves DNS, or fetches any URL.
All checks inspect the URL string locally to prevent SSRF attacks and
to avoid confirming to scammers that a victim's link was clicked.
"""

import ipaddress
import re
from urllib.parse import urlparse

from app.schemas import LinkFinding

# Matches http(s)://... or www.... URLs while avoiding trailing punctuation.
URL_PATTERN = re.compile(
    r"(?i)\b((?:https?://|www\.)[^\s<>'\"`]+)",
)

SHORTENER_DOMAINS = {
    "bit.ly",
    "tinyurl.com",
    "t.co",
    "cutt.ly",
    "rb.gy",
    "is.gd",
    "goo.gl",
    "shorturl.at",
    "tiny.cc",
    "ow.ly",
    "t.ly",
    "rebrand.ly",
    "buff.ly",
}

SUSPICIOUS_TLDS = {
    ".xyz",
    ".top",
    ".click",
    ".loan",
    ".vip",
    ".icu",
    ".work",
    ".online",
    ".buzz",
    ".info",
    ".tk",
    ".ml",
    ".ga",
    ".cf",
    ".gq",
    ".rest",
    ".cam",
    ".zip",
}

# Known genuine official domains so we don't falsely mark official links as lookalikes.
OFFICIAL_DOMAINS = {
    "sbi.co.in",
    "onlinesbi.sbi",
    "hdfcbank.com",
    "icicibank.com",
    "axisbank.com",
    "kotak.com",
    "pnbindia.in",
    "bankofbaroda.in",
    "paytm.com",
    "phonepe.com",
    "gpay.app",
    "pay.google.com",
    "npci.org.in",
    "uidai.gov.in",
    "incometax.gov.in",
    "cybercrime.gov.in",
    "irctc.co.in",
    "indiapost.gov.in",
    "amazon.in",
    "flipkart.com",
    "rbi.org.in",
}

# Brand / high-trust keywords frequently impersonated in Indian phishing domains.
IMPERSONATED_KEYWORDS = (
    "sbi",
    "hdfc",
    "icici",
    "axis",
    "kotak",
    "pnb",
    "paytm",
    "phonepe",
    "gpay",
    "upi",
    "npci",
    "uidai",
    "aadhaar",
    "pan",
    "irctc",
    "indiapost",
    "rbi",
    "kbc",
    "kyc",
    "bank",
    "refund",
    "reward",
    "parcel",
    "amazon",
    "flipkart",
)

# Common digit/character substitutions used in lookalike domains (e.g. payt0m, sb1).
HOMOGLYPH_SUBS = str.maketrans({"0": "o", "1": "i", "3": "e", "5": "s", "@": "a"})

FLAG_DESCRIPTIONS = {
    "URL_SHORTENER": "Uses a URL shortener that hides the real website destination.",
    "IP_ADDRESS_URL": "Uses a raw IP address instead of a real domain name.",
    "PUNYCODE_DOMAIN": "Uses punycode (xn--), which can disguise lookalike letters.",
    "LOOKALIKE_DOMAIN": "Domain mimics a known bank, UPI app, or government service.",
    "USERINFO_TRICK": "Contains '@' in the URL, a classic trick to disguise the real host.",
    "SUBDOMAIN_SPOOF": "Has many subdomains to hide the actual root domain.",
    "SUSPICIOUS_TLD": "Uses a domain ending frequently abused by phishing sites.",
    "INSECURE_HTTP": "Uses unencrypted HTTP instead of HTTPS.",
}


def _strip_trailing_punctuation(url: str) -> str:
    return url.rstrip(".,;:!?)]}\"'")


def _is_official_host(host: str) -> bool:
    """Return True only for exact official domains or real subdomains of them.

    Example:
    - 'sbi.co.in' -> True
    - 'retail.sbi.co.in' -> True
    - 'sbi.co.in.evil.xyz' -> False (does NOT end with '.sbi.co.in')
    """
    return any(host == dom or host.endswith("." + dom) for dom in OFFICIAL_DOMAINS)


def _is_ip_address(host: str) -> bool:
    try:
        ipaddress.ip_address(host)
        return True
    except ValueError:
        return False


def _looks_like_impersonation(host: str) -> bool:
    if _is_official_host(host):
        return False

    # Normalize common leetspeak digits (e.g. payt0m -> paytom, sb1 -> sbi)
    normalized = host.translate(HOMOGLYPH_SUBS)
    # Match whole tokens or hyphenated parts to avoid random short-substring hits
    # like "bank" inside unrelated words? Here banking/brand words in unknown hosts
    # with hyphens or phishing cues are high signal.
    parts = re.split(r"[.\-]", normalized)
    if any(part in IMPERSONATED_KEYWORDS for part in parts):
        return True

    # Catch subtle lookalikes like "sb1", "payt0m", "hdfc1"
    for kw in ("sbi", "hdfc", "icici", "paytm", "phonepe", "amazon", "flipkart", "irctc"):
        if kw in normalized:
            return True

    return False


def analyze_links(text: str) -> list[LinkFinding]:
    """Extract URLs from text and inspect them strictly as strings."""
    findings: list[LinkFinding] = []
    seen: set[str] = set()

    for match in URL_PATTERN.finditer(text):
        raw_url = _strip_trailing_punctuation(match.group(1))
        if raw_url in seen:
            continue
        seen.add(raw_url)

        parse_target = raw_url if raw_url.lower().startswith(("http://", "https://")) else "http://" + raw_url
        parsed = urlparse(parse_target)
        host = (parsed.hostname or "").lower().removeprefix("www.")
        flags: list[str] = []

        if not host:
            continue

        if raw_url.lower().startswith("http://"):
            flags.append("INSECURE_HTTP")

        if "@" in parsed.netloc:
            flags.append("USERINFO_TRICK")

        if _is_ip_address(host):
            flags.append("IP_ADDRESS_URL")

        if host in SHORTENER_DOMAINS:
            flags.append("URL_SHORTENER")

        if "xn--" in host:
            flags.append("PUNYCODE_DOMAIN")

        if any(host.endswith(tld) for tld in SUSPICIOUS_TLDS):
            flags.append("SUSPICIOUS_TLD")

        if host.count(".") >= 3 and not _is_official_host(host):
            flags.append("SUBDOMAIN_SPOOF")

        if _looks_like_impersonation(host):
            flags.append("LOOKALIKE_DOMAIN")

        if not flags:
            # Official or plain HTTPS link with no red flags.
            continue

        high_risk_flags = {
            "IP_ADDRESS_URL",
            "URL_SHORTENER",
            "PUNYCODE_DOMAIN",
            "LOOKALIKE_DOMAIN",
            "USERINFO_TRICK",
        }
        if any(f in high_risk_flags for f in flags):
            risk_level = "HIGH"
        elif "SUSPICIOUS_TLD" in flags or "SUBDOMAIN_SPOOF" in flags:
            risk_level = "MEDIUM"
        else:
            risk_level = "LOW"

        findings.append(LinkFinding(url=raw_url, flags=flags, risk_level=risk_level))

    return findings
