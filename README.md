# 🛡️ ScamShield — AI-Powered Scam Detection

ScamShield is a full-stack cybersecurity and machine learning application that identifies likely scams in text messages and UPI payment screenshots. It combines machine learning, rule-based detection and optical character recognition (OCR) to provide explainable risk assessments.

## 🚀 Live Demo

**[Launch ScamShield](https://scamshield-fma6.onrender.com)**

| Component | Hosting | Link |
|---|---|---|
| React frontend | Render Static Site | [Live website](https://scamshield-fma6.onrender.com) |
| Spring Boot backend | Render Docker Web Service | [Health check](https://scamshield-api-kzpc.onrender.com/api/v1/health) |
| FastAPI ML service | Render Docker Web Service | [Health check](https://scamshield-ml-nm5g.onrender.com/health) |
| PostgreSQL | Neon, Singapore | Private credentials |
| Source code | GitHub | [Repository](https://github.com/kl2400032691/ScamShield) |

> Free Render web services may spin down when idle. The first request can take a minute or longer. Please wait and retry if necessary.

## Problem Statement

Fraudulent messages, fake KYC requests, OTP scams, lottery and job scams, and misleading payment screenshots can put users at financial risk. ScamShield helps users recognize warning signs without visiting suspicious links or storing uploaded images.

## Features

- User registration and login with JWT authentication and BCrypt password hashing.
- Text message scanning with Safe, Suspicious or Likely Scam verdicts.
- Risk score from 0 to 100, scam type, highlighted risky phrases, explanations and recommended next steps.
- Screenshot scanning using Tesseract OCR, including UPI payment screenshots.
- Hybrid detection using TF-IDF, Logistic Regression and scam-specific rules.
- Personal scan history, deletion and prediction feedback.
- Dashboard with verdict distribution charts.
- Optional Gemini-powered explanations; core detection works without an API key.

## Technology Stack

| Layer | Technologies |
|---|---|
| Frontend | React, Vite, Tailwind CSS, Recharts |
| Backend | Java, Spring Boot 3.4.5, Spring Security, JWT (JJWT), BCrypt, JPA, Flyway, Maven |
| Machine learning | Python, FastAPI, scikit-learn, TF-IDF, Logistic Regression, Joblib |
| Image processing | Tesseract OCR |
| Database | PostgreSQL, Neon |
| Deployment | Docker, Docker Compose, Render, GitHub |
| Optional AI | Google Gemini |

## System Architecture

```mermaid
flowchart TD
    U[User browser] --> F[React frontend - Render Static Site]
    F -->|REST API / JWT| B[Spring Boot backend - Render]
    B -->|Scan request| M[FastAPI ML service - Render]
    M --> T[TF-IDF + Logistic Regression + Rules + OCR]
    T --> M
    M --> B
    B -->|JPA / JDBC over TLS| D[(Neon PostgreSQL)]
    B -. Optional explanations .-> G[Gemini API]
    B --> F
```

1. The user submits a message or screenshot through React.
2. Spring Boot authenticates the request and applies input validation and privacy controls.
3. FastAPI performs the relevant OCR, ML classification and rule-based analysis.
4. The backend stores scan results in PostgreSQL and returns the assessment to the frontend.

## Machine Learning

- Dataset: UCI SMS Spam Collection and labelled India-specific examples.
- Text representation: TF-IDF.
- Classifier: Logistic Regression.
- Hybrid analysis: ML predictions combined with scam-specific rules.
- Evaluation: reproducible train/test split, accuracy, precision, recall, F1 and confusion matrix. Synthetic examples are identified separately from real-data scores.
- Model artifact: `ml-service/models/spam_tfidf_lr.joblib`.
- Model metadata: `ml-service/models/model_meta.json`.
- Deployed model version: `tfidf-lr-v1`.

The ML health endpoint returned the following during deployment verification:

```json
{"status":"ok","modelLoaded":true,"modelVersion":"tfidf-lr-v1"}
```

See [ML service documentation](ml-service/README.md) for training and evaluation details.

## Project Structure

```text
ScamShield/
├── frontend/                 # React application
├── backend/                  # Spring Boot REST API
│   ├── src/
│   ├── pom.xml
│   ├── settings.xml          # Maven Central mirror configuration
│   └── Dockerfile
├── ml-service/               # FastAPI, ML and OCR
│   ├── app/
│   ├── training/
│   ├── models/
│   └── Dockerfile
├── .env.example
└── README.md
```

## Run Locally

Prerequisites: Git, Docker and Docker Compose.

```bash
git clone https://github.com/kl2400032691/ScamShield.git
cd ScamShield
```

Copy `.env.example` to `.env` (`Copy-Item .env.example .env` in PowerShell, or `cp .env.example .env` in Bash). Fill in the required local credentials and secrets, then run:

```bash
docker compose up --build
```

| Service | Local address |
|---|---|
| Frontend | http://localhost:5173 |
| Backend | http://localhost:8080 |
| ML service | http://localhost:8000 |
| PostgreSQL | localhost:5432 |

## Cloud Deployment

The application is deployed using separate Render services and a Neon PostgreSQL database in Singapore.

| Service | Root directory | Configuration |
|---|---|---|
| ML | `ml-service` | Docker, `PORT=8000` |
| Backend | `backend` | Docker, `PORT=8080` |
| Frontend | `frontend` | Static Site, `npm install && npm run build`, publish `dist` |

### Backend environment variables

| Variable | Example / purpose |
|---|---|
| `PORT` | `8080` |
| `DB_URL` | `jdbc:postgresql://HOST/DBNAME?sslmode=require` |
| `POSTGRES_USER` | Neon database role |
| `POSTGRES_PASSWORD` | Private database password |
| `JWT_SECRET` | Strong private signing secret |
| `ML_SERVICE_URL` | `https://scamshield-ml-nm5g.onrender.com` |
| `ML_REQUEST_TIMEOUT_MS` | `90000` |
| `CORS_ALLOWED_ORIGINS` | `https://scamshield-fma6.onrender.com` |

### Frontend environment variable

```env
VITE_API_BASE_URL=https://scamshield-api-kzpc.onrender.com/api/v1
```

Configure a static-site rewrite from `/*` to `/index.html` for React client-side routing. Keep all database credentials and signing secrets in backend environment variables only.

### Deployment troubleshooting

- Maven HTTP 429: the backend uses `settings.xml` with an alternative Maven Central mirror to resolve dependency-download rate limits.
- ML health reports `modelLoaded: false`: verify that the trained Joblib artifact and metadata are included in the Docker build context.
- Frontend cannot reach the API: verify `VITE_API_BASE_URL`, backend CORS settings and service health.

## Backend API Endpoints

| Method | Endpoint | Authentication |
|---|---|---|
| GET | `/api/v1/health` | No |
| POST | `/api/v1/auth/register` | No |
| POST | `/api/v1/auth/login` | No |
| GET | `/api/v1/auth/me` | Yes |
| POST | `/api/v1/scans` | Yes |
| GET | `/api/v1/scans` | Yes |
| GET | `/api/v1/scans/{id}` | Yes |
| DELETE | `/api/v1/scans/{id}` | Yes |
| POST | `/api/v1/scans/{id}/feedback` | Yes |
| GET | `/api/v1/dashboard/summary` | Yes |

## Security and Privacy

- JWT authentication, BCrypt password hashing and user-specific access controls.
- Input validation, image size limits (5 MB), scan rate limiting and configurable CORS.
- Sensitive phone, account and UPI identifiers are masked before ML processing, logging or storage as described in the project design.
- OCR text is treated as untrusted data, not instructions.
- Uploaded images are not retained by design.
- Never commit `.env`, database passwords, JWT secrets or API keys.

## Try the Demo

1. Register a test account and log in.
2. Scan a sample message: `Congratulations! You won ₹50,000. Share your OTP immediately to claim your reward.`
3. Review the verdict, risk score and explanation.
4. Upload a dummy payment screenshot without real personal or financial information.
5. Explore scan history, feedback and dashboard charts.

## Limitations

- The ML classifier primarily supports English; Hindi and Telugu rely on rule-based detection.
- Predictions can contain false positives and false negatives.
- A screenshot cannot establish whether a payment actually occurred. Always verify transactions using your bank or UPI app.
- Free hosting may introduce cold-start delays and resource limits.
- This is an educational security-assistance project, not a guarantee against fraud.

## Future Enhancements

- Multilingual ML classification and improved OCR.
- Larger, more diverse fraud datasets and ongoing model evaluation.
- Enhanced phishing URL analysis and model monitoring.
- Automated integration testing and deployment health checks.

## Contributing

Keep changes modular, documented and reproducible. Do not commit secrets or sensitive user data.

## License

MIT (as stated in the original project README).

---

Built as a B.Tech CSE project combining full-stack development, cybersecurity, machine learning and cloud deployment.
