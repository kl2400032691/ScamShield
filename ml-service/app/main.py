"""FastAPI application for ScamShield's stateless ML detection service.

Endpoints (internal — called by Spring Boot):
- GET  /health   -> service & model status
- POST /analyze  -> hybrid scam scoring (ML + rules + static link analysis)
"""

from contextlib import asynccontextmanager
import json
from pathlib import Path

from fastapi import FastAPI, HTTPException
import joblib

from app.detector import analyze_message
from app.schemas import AnalyzeRequest, AnalyzeResponse, HealthResponse

SERVICE_ROOT = Path(__file__).resolve().parent.parent
MODEL_PATH = SERVICE_ROOT / "models" / "spam_tfidf_lr.joblib"
META_PATH = SERVICE_ROOT / "models" / "model_meta.json"

model_state = {
    "model": None,
    "version": "unloaded",
}


def load_model() -> None:
    """Load the trained scikit-learn pipeline once on startup."""
    if not MODEL_PATH.exists():
        model_state["model"] = None
        model_state["version"] = "missing"
        return

    model_state["model"] = joblib.load(MODEL_PATH)
    version = "tfidf-lr-v1"
    if META_PATH.exists():
        meta = json.loads(META_PATH.read_text(encoding="utf-8"))
        version = meta.get("model_version", version)
    model_state["version"] = version


@asynccontextmanager
async def lifespan(_app: FastAPI):
    load_model()
    yield


app = FastAPI(
    title="ScamShield ML Service",
    description="Hybrid scam detection using TF-IDF + Logistic Regression, rules, and static URL analysis.",
    version="1.0.0",
    lifespan=lifespan,
)


@app.get("/health", response_model=HealthResponse)
def health() -> HealthResponse:
    loaded = model_state["model"] is not None
    return HealthResponse(
        status="ok" if loaded else "degraded",
        modelLoaded=loaded,
        modelVersion=model_state["version"],
    )


@app.post("/analyze", response_model=AnalyzeResponse)
def analyze(payload: AnalyzeRequest) -> AnalyzeResponse:
    if model_state["model"] is None:
        raise HTTPException(
            status_code=503,
            detail="ML model is not loaded. Run training/train_and_eval.py first.",
        )

    return analyze_message(
        text=payload.text,
        model=model_state["model"],
        model_version=model_state["version"],
        language=payload.language,
    )
