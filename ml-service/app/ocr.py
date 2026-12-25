"""In-memory OCR for message and payment screenshots.

Image bytes are decoded only in memory. Nothing is written to disk or a database.
"""

import io
import re

from fastapi import HTTPException

MAX_BYTES = 5 * 1024 * 1024
ALLOWED_TYPES = {
    "image/png",
    "image/jpeg",
    "image/jpg",
    "image/webp",
    "image/pjpeg",
}

SUCCESS_CLAIM = re.compile(
    r"(?i)(payment\s+successful|paid\s+successfully|transaction\s+successful|"
    r"money\s+received|received\s+successfully|भुगतान\s+सफल|సక్సెస్)"
)
PENDING_OR_FAILED = re.compile(r"(?i)\b(pending|failed|declined|processing|असफल|విఫలం)\b")
QR_OR_COLLECT = re.compile(r"(?i)(scan\s+(?:the\s+)?qr|upi\s+collect|collect\s+request|क्यूआर|క్యూఆర్)")

SCREENSHOT_WARNING = (
    "A screenshot can never prove that a payment actually happened. "
    "Always check your bank/UPI app directly."
)


def extract_screenshot(image_bytes: bytes, content_type: str | None) -> dict:
    """OCR one uploaded image and flag payment-screenshot inconsistencies."""
    media_type = (content_type or "").split(";")[0].strip().lower()
    if media_type not in ALLOWED_TYPES:
        raise HTTPException(
            status_code=415,
            detail="Unsupported image type. Use PNG, JPEG, or WebP.",
        )
    if not image_bytes:
        raise HTTPException(status_code=400, detail="The uploaded image is empty.")
    if len(image_bytes) > MAX_BYTES:
        raise HTTPException(status_code=413, detail="Image exceeds the 5 MB limit.")

    try:
        from PIL import Image
        import pytesseract
    except ImportError as exc:
        raise HTTPException(
            status_code=503,
            detail="OCR libraries are not installed in the ML service.",
        ) from exc

    try:
        image = Image.open(io.BytesIO(image_bytes))
        image.load()
        text = pytesseract.image_to_string(image) or ""
    except pytesseract.TesseractNotFoundError as exc:
        raise HTTPException(
            status_code=503,
            detail="Tesseract OCR is not installed on this machine.",
        ) from exc
    except Exception as exc:
        raise HTTPException(
            status_code=400,
            detail="Could not read text from this image.",
        ) from exc

    signals: list[str] = []
    if SUCCESS_CLAIM.search(text):
        signals.append("PAYMENT_SUCCESS_CLAIM")
    if PENDING_OR_FAILED.search(text):
        signals.append("PENDING_OR_FAILED")
    if QR_OR_COLLECT.search(text):
        signals.append("QR_OR_COLLECT_REQUEST")

    return {
        "extracted_text": text.strip(),
        "signals": signals,
        "warning": SCREENSHOT_WARNING,
    }
