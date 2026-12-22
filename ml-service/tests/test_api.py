"""Automated pytest suite for the ScamShield ML service (Phase 2)."""

import socket
import sys
from pathlib import Path

from fastapi.testclient import TestClient
import pytest

SERVICE_ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SERVICE_ROOT))

from app.link_analyzer import analyze_links  # noqa: E402
from app.main import app  # noqa: E402


@pytest.fixture(scope="module")
def client():
    # Using context manager triggers FastAPI lifespan so the trained model loads.
    with TestClient(app) as test_client:
        yield test_client


def test_health_reports_model_loaded(client):
    res = client.get("/health")
    assert res.status_code == 200
    body = res.json()
    assert body["status"] == "ok"
    assert body["modelLoaded"] is True
    assert body["modelVersion"] == "tfidf-lr-v1"


def test_kyc_phishing_with_shortener_flagged_likely_scam(client):
    res = client.post(
        "/analyze",
        json={
            "text": "URGENT! Your SBI KYC expired. Update at http://bit.ly/3xyz or account will be blocked.",
            "language": "en",
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] == "LIKELY_SCAM"
    assert body["risk_score"] >= 65
    assert body["scam_type"] == "KYC_PHISHING"
    assert any("bit.ly" in f["url"] and "URL_SHORTENER" in f["flags"] for f in body["link_findings"])
    assert any("1930" in step for step in body["next_steps"])


def test_upi_pin_to_receive_scam_detected(client):
    res = client.post(
        "/analyze",
        json={"text": "You got Rs 5000 cashback! Enter your UPI PIN to receive the amount."},
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] == "LIKELY_SCAM"
    assert body["scam_type"] == "OTP_PIN_SCAM"


def test_job_fee_scam_detected(client):
    res = client.post(
        "/analyze",
        json={
            "text": "Work from home part-time job! Earn Rs 3000 daily. Pay Rs 999 registration fee on Telegram HR."
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] == "LIKELY_SCAM"
    assert body["scam_type"] == "JOB_FEE_SCAM"


def test_lottery_scam_detected(client):
    res = client.post(
        "/analyze",
        json={"text": "Congratulations! You won Rs 25,00,000 in KBC lucky draw. Claim your prize now."},
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] in ("SUSPICIOUS", "LIKELY_SCAM")
    assert body["scam_type"] == "LOTTERY_REWARD"


def test_genuine_otp_warning_not_falsely_flagged(client):
    res = client.post(
        "/analyze",
        json={
            "text": "482910 is your OTP for login. It is valid for 10 minutes. Do NOT share this OTP with anyone."
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] == "SAFE"
    assert body["risk_score"] < 35


def test_genuine_pin_cvv_reminder_not_falsely_flagged(client):
    res = client.post(
        "/analyze",
        json={
            "text": "Reminder from your bank: Never share your UPI PIN, ATM PIN, or CVV with anyone over call, SMS, or WhatsApp."
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] == "SAFE"


def test_negation_in_previous_sentence_does_not_hide_scam(client):
    res = client.post(
        "/analyze",
        json={
            "text": "Do not share OTP with strangers. Now reply with your CVV and card number to stop deactivation."
        },
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] == "LIKELY_SCAM"
    assert body["scam_type"] == "OTP_PIN_SCAM"


def test_genuine_casual_message_safe(client):
    res = client.post(
        "/analyze",
        json={"text": "Hey, are we still meeting at the library at 4 PM to practice our slides?"},
    )
    assert res.status_code == 200
    body = res.json()
    assert body["verdict"] == "SAFE"
    assert body["scam_type"] == "NONE"


def test_link_analyzer_never_opens_urls_and_catches_spoofs(monkeypatch):
    def block_network(*_args, **_kwargs):
        raise AssertionError("Link analyzer must NEVER open network connections!")

    monkeypatch.setattr(socket, "create_connection", block_network)

    findings = analyze_links(
        "Fake ip http://103.21.244.10/kyc "
        "spoof https://sbi.co.in.verify-login.xyz/auth "
        "short https://tinyurl.com/abc12 "
        "real https://sbi.co.in "
        "cyber https://cybercrime.gov.in"
    )
    by_url = {f.url: f for f in findings}

    assert "IP_ADDRESS_URL" in by_url["http://103.21.244.10/kyc"].flags
    assert "LOOKALIKE_DOMAIN" in by_url["https://sbi.co.in.verify-login.xyz/auth"].flags
    assert "URL_SHORTENER" in by_url["https://tinyurl.com/abc12"].flags
    # Official domains must NOT be flagged
    assert "https://sbi.co.in" not in by_url
    assert "https://cybercrime.gov.in" not in by_url


def test_invalid_short_input_rejected(client):
    res = client.post("/analyze", json={"text": "hi"})
    assert res.status_code == 422
