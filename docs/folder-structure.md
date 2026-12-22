# ScamShield Folder Structure

This layout keeps the three services cleanly separated so each one can be built, tested, and explained independently.

```text
ScamSheild/
├── .env.example                 # Template for all secrets & config (copy to .env)
├── .gitignore                   # Blocks secrets, build outputs, node_modules, venvs
├── docker-compose.yml           # [Phase 5] Runs postgres, ml-service, backend, frontend
├── README.md                    # [Phase 7] Setup, architecture diagram, metrics, demo script
│
├── docs/
│   ├── folder-structure.md      # This file (Phase 1)
│   ├── api-contract.md          # Complete REST contract across all services (Phase 1)
│   └── db-schema.sql            # PostgreSQL schema & design notes (Phase 1)
│
├── ml-service/                  # [Phase 2 + 6] Python + FastAPI + scikit-learn + Tesseract
│   ├── requirements.txt
│   ├── Dockerfile               # [Phase 5]
│   ├── data/
│   │   ├── raw/                 # Public UCI SMS Spam Collection (downloaded by script)
│   │   ├── synthetic/           # Clearly labelled India-specific synthetic examples
│   │   └── README.md            # Data provenance, spam != scam note, language limits
│   ├── training/
│   │   ├── train_and_eval.py    # Trains TF-IDF + Logistic Regression, prints real metrics
│   │   └── evaluation_report.md # Auto-generated real precision/recall/F1 + confusion matrix
│   ├── models/                  # Trained .joblib pipeline (gitignored; generated locally)
│   ├── app/
│   │   ├── main.py              # FastAPI app (/health, /analyze, [Phase 6] /analyze-image)
│   │   ├── schemas.py           # Pydantic request/response models
│   │   ├── detector.py          # Hybrid combiner (ML probability + rules + link analysis)
│   │   ├── rules.py             # Keyword & pattern rules (OTP, KYC, urgency, jobs, lottery)
│   │   ├── link_analyzer.py     # Static URL inspection (never opens/fetches links)
│   │   └── ocr.py               # [Phase 6] In-memory Tesseract OCR + inconsistency checks
│   └── tests/
│       └── test_api.py          # Automated pytest suite
│
├── backend/                     # [Phase 3 + 6] Java 17 + Spring Boot 3 + JWT + JPA
│   ├── pom.xml
│   ├── Dockerfile               # [Phase 5]
│   └── src/
│       ├── main/
│       │   ├── java/com/scamshield/
│       │   │   ├── config/      # SecurityConfig, CorsConfig, AppConfig
│       │   │   ├── security/    # JwtService, JwtAuthFilter, RateLimitFilter
│       │   │   ├── auth/        # Register/Login controller, service, DTOs
│       │   │   ├── user/        # User entity, repository, Role enum
│       │   │   ├── scan/        # Scan entity, controller, service, DTOs, PiiMasker
│       │   │   ├── ml/          # HTTP client calling FastAPI ml-service
│       │   │   ├── ai/          # Optional GeminiExplanationService (safe fallback)
│       │   │   ├── feedback/    # "This result was wrong" controller, entity, service
│       │   │   ├── dashboard/   # Aggregated stats controller & DTOs
│       │   │   ├── admin/       # [Phase 6] ADMIN-only feedback review endpoints
│       │   │   └── common/      # GlobalExceptionHandler, ApiError DTO
│       │   └── resources/
│       │       ├── application.yml
│       │       └── db/migration/V1__init.sql  # Mirrors docs/db-schema.sql via Flyway
│       └── test/                # JUnit / MockMvc unit & security tests
│
├── frontend/                    # [Phase 4 + 6] React (Vite) + Tailwind CSS + Recharts
│   ├── package.json
│   ├── Dockerfile               # [Phase 5]
│   └── src/
│       ├── api/                 # Axios/fetch wrapper with JWT header & error handling
│       ├── context/             # AuthContext, ThemeContext (dark mode), [Phase 6] I18nContext
│       ├── components/          # Navbar, VerdictBadge, RiskMeter, HighlightedText, Disclaimer
│       ├── pages/
│       │   ├── LoginPage.jsx
│       │   ├── RegisterPage.jsx
│       │   ├── ScanPage.jsx
│       │   ├── ResultPage.jsx
│       │   ├── HistoryPage.jsx
│       │   ├── DashboardPage.jsx
│       │   ├── HelpPage.jsx
│       │   └── AdminFeedbackPage.jsx  # [Phase 6]
│       └── i18n/                # [Phase 6] en.json, hi.json, te.json
│
└── infra/                       # [Phase 5 + 7] Nginx config, smoke test script, deploy notes
```

## Key Design Decisions (Interview Highlights)
1. **Single API Gateway**: The React frontend calls only Spring Boot. Spring Boot handles authentication, rate limiting, PII masking, and persistence. The FastAPI ML service stays private on the internal Docker network.
2. **Defense in Depth**: PII is masked in Spring Boot *before* saving to PostgreSQL and *before* sending text to the optional Gemini API.
3. **Stateless ML Service**: FastAPI stores no user data and no images, making it easy to test and scale independently.
