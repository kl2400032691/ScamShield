# ScamShield

Detect likely scams in messages and UPI payment screenshots. Built as a B.Tech CSE interview-ready project using free tools only.

## Problem
Scam messages (OTP fraud, fake KYC, lottery/job scams, payment fraud) and fake UPI payment screenshots target users daily. ScamShield gives a real-time verdict (Safe / Suspicious / Likely Scam) with a 0-100 risk score, highlighted risky phrases, reasons, next steps, and a personal dashboard — without visiting any link or storing uploaded images.

## Stack
- **Frontend**: React + Vite, Tailwind CSS, Recharts
- **Backend**: Java 17, Spring Boot 3, Spring Security, JWT (JJWT), BCrypt, JPA, Flyway
- **ML**: Python, FastAPI, scikit-learn (TF-IDF + Logistic Regression), Tesseract OCR
- **Database**: PostgreSQL
- **DevOps**: Docker Compose
- **Optional AI**: Google Gemini for friendly explanations (app works without it)

## Security
- Input validation, size limits (5 MB images), rate limiting (scans/min), CORS config
- Phone/account/UPI IDs masked **before** ML, logging, or storage
- JWT + BCrypt; users see only their own data
- `.env.example` provided; `.env` is in `.gitignore`; never commit real secrets
- Treats OCR text as data, never as instructions

## Architecture
```
React (Vite) --> Spring Boot (8080) --> FastAPI ML (8000)
     ^                                     |
     |                                     v
  User browser                     PostgreSQL (5432)
```
1. React sends text/image to Spring Boot
2. Spring Boot masks PII, calls FastAPI for ML + rules + link analysis
3. Result saved to PostgreSQL and returned to React
4. Optional Gemini only for friendly explanation text

## ML Model
- Trained on UCI SMS Spam Collection + labelled India examples
- Marks synthetic data clearly; keeps it out of real-data scores
- Reproducible train/test split
- Reports precision, recall, F1, accuracy, and confusion matrix

See `ml-service/README.md` for training details.

## Setup
```bash
# 1. Copy env example and fill secrets
cp .env.example .env

# 2. Start everything
docker compose up --build

# Services:
# Frontend: http://localhost:5173
# Backend:  http://localhost:8080
# ML:       http://localhost:8000
# DB:       localhost:5432
```

Manual fallback:
```bash
# Backend
cd backend && mvn spring-boot:run

# ML
cd ml-service && uvicorn app.main:app --reload --app-dir ml-service

# Frontend
cd frontend && npm install && npm run dev
```

## API Endpoints (Backend)
| Method | Endpoint | Description | Auth |
|---|---|---|---|
| POST | `/api/v1/auth/register` | Register user | No |
| POST | `/api/v1/auth/login` | Login, returns JWT | No |
| GET | `/api/v1/auth/me` | Current user | Yes |
| POST | `/api/v1/scans` | Scan text/screenshot | Yes |
| GET | `/api/v1/scans` | List user scans | Yes |
| GET | `/api/v1/scans/{id}` | Get scan details | Yes |
| DELETE | `/api/v1/scans/{id}` | Delete own scan | Yes |
| POST | `/api/v1/scans/{id}/feedback` | Submit feedback | Yes |
| GET | `/api/v1/dashboard/summary` | Dashboard charts data | Yes |

## Demo Script (for interviews)
1. Register/login as a new user
2. Paste a scam message ("OTP: 123456 to verify KYC, click link...")
3. Observe Likely Scam verdict, score, highlighted phrases, reasons
4. Go to History to see your scan; delete one
5. Submit feedback on a wrong prediction
6. Open Dashboard to see verdict distribution charts
7. Open Help page for 1930 / cybercrime.gov.in / OTP safety info

## Limitations
- ML is English-only; Telugu/Hindi use rule-based detection only
- Screenshots can never prove a payment happened
- Gemini is optional; friendly explanations skipped if no API key

## Contributing
Keep changes modular, commented, and free-tool only. No mock data or hardcoded secrets.

## License
MIT