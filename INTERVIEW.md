# ScamShield — Interview Preparation Guide

Use this to explain your design decisions, architecture, security, and ML results in interviews.

## 1. Architecture Overview

React (Vite) → Spring Boot (Java 17) → FastAPI ML (Python) → PostgreSQL

- **Frontend** never calls FastAPI or Gemini directly. All traffic goes through Spring Boot.
- **Backend** masks PII (phone, UPI, account numbers) before sending text to ML or saving to DB.
- **ML Service** returns verdict, score, risky phrases, link findings, and reasons.
- **Gemini** is optional and only used for a friendly explanation sentence. App works without it.

## 2. Folder Responsibilities

| Folder | Role |
|--------|------|
| `frontend/` | React UI, login, scan page, results, history, dashboard, help |
| `backend/` | Auth (JWT/BCrypt), scan service, PII masking, rate limiting, dashboard |
| `ml-service/` | FastAPI, TF-IDF + Logistic Regression, rules, URL analysis, OCR |
| `docs/` | DB schema, API contract, folder structure |

## 3. Likely Interview Questions & Answers

### Q1. How does the scan flow work?
1. User submits text or screenshot from React.
2. Spring Boot validates input, checks rate limit, masks PII (phone/UPI/account numbers).
3. Backend calls FastAPI `/analyze` with masked text.
4. FastAPI runs hybrid scoring: TF-IDF + Logistic Regression probability + rule engine + static URL analysis (never opens URLs).
5. Backend optionally asks Gemini for a friendly explanation (skipped if no API key).
6. Result saved to PostgreSQL and returned to React with verdict, score, phrases, reasons, and next steps.

### Q2. What are the verdict thresholds?
- **LIKELY_SCAM**: risk score ≥ 65
- **SUSPICIOUS**: 35–64
- **SAFE**: below 35

### Q3. How do you handle Hindi and Telugu?
Detection language is detected from the script in the text (Devanagari → hi, Telugu → te). ML is trained on English UCI SMS data only, so Hindi/Telugu are **rule-only** and we never claim ML support for them.

### Q4. How is PII handled?
Phone numbers, bank accounts, and UPI IDs are masked before ML, logging, Gemini, or DB storage. Highlights stay aligned with masked text.

### Q5. Is the ML model real or mock?
It is a real scikit-learn TF-IDF + Logistic Regression pipeline trained on UCI SMS Spam Collection + labelled India examples. Synthetic data is clearly marked and excluded from real metrics. We report real precision, recall, F1, accuracy, and confusion matrix.

### Q6. How is security handled?
- BCrypt password hashing
- JWT stateless auth with expiration
- Users only see their own scans (findByIdAndUserId prevents IDOR)
- Rate limiting per user per minute
- CORS restricted to frontend origins
- Input validation and size limits (5 MB images)
- Safe error messages (no stack traces leaked)

### Q7. Can a screenshot prove a payment happened?
No. OCR text is treated as data only. We show a warning: "A screenshot can never prove that a payment actually happened. Always check your bank/UPI app directly." Images are never stored.

### Q8. What if Gemini API key is missing?
The app works fully without Gemini. Friendly explanation is simply omitted; ML verdict, score, and reasons still display.

### Q9. How does history/feedback work?
Users list only their own scans. They can delete their own scans. Feedback on wrong predictions is stored per scan per user. Dashboard charts are built from real DB data.

### Q10. How do you run the project?
```bash
docker compose up --build
```
Frontend: http://localhost:5173 | Backend: http://localhost:8080 | ML: http://localhost:8000 | DB: localhost:5432
