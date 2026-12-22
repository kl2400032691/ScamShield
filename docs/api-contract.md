# ScamShield REST API Contract

- **Public API Base URL (Spring Boot):** `http://localhost:8080/api/v1`
- **Internal ML API Base URL (FastAPI):** `http://localhost:8000` (called ONLY by Spring Boot, never directly by the browser)
- **Authentication:** `Authorization: Bearer <jwt_token>` on all protected endpoints.
- **Content-Type:** `application/json` (except Phase 6 screenshot upload: `multipart/form-data`).
- **Disclaimer:** All scan responses include `estimateDisclaimer: true` and a human-readable notice that results are automated estimates and may be wrong.

---

## Standard Error Format (Spring Boot)

```json
{
  "timestamp": "2026-12-22T11:20:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Message text must be between 5 and 2000 characters.",
  "path": "/api/v1/scans",
  "details": {
    "message": "size must be between 5 and 2000"
  }
}
```

Common status codes: `400` Validation error · `401` Missing/invalid JWT · `403` Forbidden (other user's resource or non-ADMIN) · `404` Not found · `409` Conflict (email already registered / duplicate feedback) · `413` File too large · `415` Unsupported media type · `429` Rate limit exceeded · `503` ML service unavailable.

---

## 1. Public Backend API (Frontend ↔ Spring Boot)

### 1.1 Auth

#### `POST /api/v1/auth/register` (Public)
Request:
```json
{
  "fullName": "Aarav Kumar",
  "email": "aarav@example.com",
  "password": "StrongPassword@123"
}
```
Validation: `fullName` 2–120 chars; valid `email`; `password` 8–72 chars.

Response `201 Created`:
```json
{
  "token": "eyJhbGciOi...",
  "tokenType": "Bearer",
  "expiresInMs": 86400000,
  "user": {
    "id": "b6d9f3a2-7c4e-4b91-a2f8-1c3e5d7a9b01",
    "fullName": "Aarav Kumar",
    "email": "aarav@example.com",
    "role": "USER",
    "preferredLanguage": "en"
  }
}
```

#### `POST /api/v1/auth/login` (Public)
Request:
```json
{
  "email": "aarav@example.com",
  "password": "StrongPassword@123"
}
```
Response `200 OK`: Same payload as `/register`.

#### `GET /api/v1/auth/me` (Protected)
Response `200 OK`: Returns the `user` object above.

---

### 1.2 Scans (Protected, Rate Limited: `SCAN_RATE_LIMIT_PER_MINUTE`)

#### `POST /api/v1/scans`
Analyzes a pasted message.

**Privacy flow inside Spring Boot:**
1. Validate input length (`5–2000` chars).
2. Mask phone numbers, bank account numbers, and UPI IDs -> `maskedText`.
3. Send `maskedText` to FastAPI `POST /analyze`.
4. If `GEMINI_API_KEY` is configured, request a friendly explanation using ONLY `maskedText` framed as untrusted data. (Fail gracefully to `aiProvider: "NONE"` if unset or errored.)
5. Save `maskedText` + analysis to PostgreSQL and return result.

Request:
```json
{
  "message": "URGENT! Your SBI KYC expired. Update at http://bit.ly/3xyz or call 9876543210.",
  "language": "en"
}
```
`language` is optional (`"en"` default; `"hi"` and `"te"` added in Phase 6).

Response `201 Created`:
```json
{
  "id": "3f9a1c2e-8b4d-4e5a-9f1b-2c3d4e5f6a7b",
  "inputType": "TEXT",
  "maskedText": "URGENT! Your SBI KYC expired. Update at http://bit.ly/3xyz or call [PHONE].",
  "detectedLanguage": "en",
  "verdict": "LIKELY_SCAM",
  "riskScore": 88,
  "mlScore": 0.79,
  "ruleScore": 92,
  "scamType": "KYC_PHISHING",
  "riskyPhrases": [
    {
      "phrase": "URGENT",
      "category": "URGENCY",
      "reason": "Pressures you to act immediately without verifying."
    },
    {
      "phrase": "KYC expired",
      "category": "KYC_THREAT",
      "reason": "Banks do not ask you to update KYC via random links."
    },
    {
      "phrase": "http://bit.ly/3xyz",
      "category": "SUSPICIOUS_LINK",
      "reason": "Uses a URL shortener that hides the real destination."
    }
  ],
  "reasons": [
    "Creates urgency to force quick action.",
    "Threatens account or KYC suspension.",
    "Contains a shortened link hiding the real website."
  ],
  "nextSteps": [
    "Do not click the link or share OTP, PIN, or card details.",
    "Verify directly through your bank's official app or printed helpline.",
    "If you already lost money, call 1930 or report at https://cybercrime.gov.in."
  ],
  "linkFindings": [
    {
      "url": "http://bit.ly/3xyz",
      "flags": ["URL_SHORTENER", "INSECURE_HTTP"],
      "riskLevel": "HIGH"
    }
  ],
  "aiExplanation": null,
  "aiProvider": "NONE",
  "piiMaskedCount": 1,
  "modelVersion": "tfidf-lr-v1",
  "disclaimer": "This result is an automated estimate and may be wrong. Always verify directly with the official organization.",
  "createdAt": "2026-12-22T11:22:10Z",
  "feedbackSubmitted": false
}
```

#### `GET /api/v1/scans?page=0&size=20&verdict=` (Protected)
Returns ONLY the authenticated user's scans, newest first. Optional `verdict` filter (`SAFE` | `SUSPICIOUS` | `LIKELY_SCAM`).

Response `200 OK`:
```json
{
  "content": [ /* array of ScanResponse objects */ ],
  "page": 0,
  "size": 20,
  "totalElements": 12,
  "totalPages": 1
}
```

#### `GET /api/v1/scans/{scanId}` (Protected)
Returns one scan owned by the authenticated user. Returns `404` if missing or owned by someone else (avoids leaking existence of other users' scan IDs).

#### `DELETE /api/v1/scans/{scanId}` (Protected)
Deletes one scan owned by the authenticated user. Returns `204 No Content`. Cascades to its feedback row.

---

### 1.3 Feedback (Protected)

#### `POST /api/v1/scans/{scanId}/feedback`
Submits "this result was wrong" feedback for a scan owned by the user.

Request:
```json
{
  "reportedVerdict": "SAFE",
  "comment": "This was a genuine reminder from my college office."
}
```
Response `201 Created`:
```json
{
  "id": "9a8b7c6d-1234-4567-89ab-cdef01234567",
  "scanId": "3f9a1c2e-8b4d-4e5a-9f1b-2c3d4e5f6a7b",
  "reportedVerdict": "SAFE",
  "comment": "This was a genuine reminder from my college office.",
  "status": "OPEN",
  "createdAt": "2026-12-22T11:25:00Z"
}
```

---

### 1.4 Dashboard (Protected)

#### `GET /api/v1/dashboard/summary`
Aggregates ONLY the authenticated user's scans.

Response `200 OK`:
```json
{
  "totalScans": 14,
  "averageRiskScore": 52.4,
  "byVerdict": [
    { "verdict": "SAFE", "count": 5 },
    { "verdict": "SUSPICIOUS", "count": 4 },
    { "verdict": "LIKELY_SCAM", "count": 5 }
  ],
  "byScamType": [
    { "scamType": "KYC_PHISHING", "count": 3 },
    { "scamType": "OTP_PIN_SCAM", "count": 2 },
    { "scamType": "SUSPICIOUS_LINK", "count": 4 },
    { "scamType": "NONE", "count": 5 }
  ],
  "recentScans": [ /* up to 5 latest scan summaries */ ]
}
```

---

### 1.5 Phase 6 Endpoints (Implemented After MVP Works)

#### `POST /api/v1/scans/screenshot` `[Phase 6, Protected, Rate Limited]`
- `multipart/form-data` with field `file` (`image/png`, `image/jpeg`, `image/webp`; max `5 MB`).
- Processed strictly **in memory** — image bytes are NEVER written to disk or DB.
- Extracted text is PII-masked before scoring/storage.
- Response matches `ScanResponse` with `inputType: "SCREENSHOT"`, plus `screenshotWarning`: `"A screenshot can never prove that a payment actually happened. Always check your bank/UPI app directly."`

#### `GET /api/v1/admin/feedback?status=OPEN` `[Phase 6, ADMIN only]`
Lists user-reported wrong results for review. Returns `403` for `USER` role.

#### `PATCH /api/v1/admin/feedback/{feedbackId}` `[Phase 6, ADMIN only]`
Updates feedback status (`OPEN` | `REVIEWED` | `RESOLVED` | `DISMISSED`) and optional `adminNote`.

---

## 2. Internal ML Service API (Spring Boot ↔ FastAPI)

#### `GET /health`
Response `200 OK`:
```json
{
  "status": "ok",
  "modelLoaded": true,
  "modelVersion": "tfidf-lr-v1"
}
```

#### `POST /analyze`
Request:
```json
{
  "text": "URGENT! Your SBI KYC expired. Update at http://bit.ly/3xyz or call [PHONE].",
  "language": "en"
}
```
Response `200 OK`:
```json
{
  "verdict": "LIKELY_SCAM",
  "risk_score": 88,
  "ml_score": 0.79,
  "rule_score": 92,
  "scam_type": "KYC_PHISHING",
  "detected_language": "en",
  "risky_phrases": [
    { "phrase": "URGENT", "category": "URGENCY", "reason": "Pressures you to act immediately without verifying." }
  ],
  "reasons": ["Creates urgency to force quick action."],
  "next_steps": ["Do not click the link or share OTP, PIN, or card details."],
  "link_findings": [
    { "url": "http://bit.ly/3xyz", "flags": ["URL_SHORTENER", "INSECURE_HTTP"], "risk_level": "HIGH" }
  ],
  "model_version": "tfidf-lr-v1"
}
```
*(Spring Boot maps snake_case from Python into camelCase JSON for React.)*

#### `POST /analyze-image` `[Phase 6]`
`multipart/form-data` image -> runs in-memory Tesseract OCR, detects suspicious payment screenshot indicators & inconsistencies, returns extracted text + analysis without saving the image.
