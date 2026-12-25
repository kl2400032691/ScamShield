"""Pydantic schemas matching docs/api-contract.md (internal ML service API)."""

from typing import Literal

from pydantic import BaseModel, Field


class AnalyzeRequest(BaseModel):
    text: str = Field(
        ...,
        min_length=5,
        max_length=2000,
        description="PII-masked message text to analyze.",
    )
    language: str = Field(
        default="en",
        max_length=10,
        description="Language hint: en (Phase 2), hi/te (expanded in Phase 6).",
    )


class RiskyPhrase(BaseModel):
    phrase: str
    category: str
    reason: str


class LinkFinding(BaseModel):
    url: str
    flags: list[str]
    risk_level: Literal["LOW", "MEDIUM", "HIGH"]


class AnalyzeResponse(BaseModel):
    verdict: Literal["SAFE", "SUSPICIOUS", "LIKELY_SCAM"]
    risk_score: int = Field(..., ge=0, le=100)
    ml_score: float = Field(..., ge=0.0, le=1.0)
    rule_score: int = Field(..., ge=0, le=100)
    scam_type: str
    detected_language: str
    risky_phrases: list[RiskyPhrase]
    reasons: list[str]
    next_steps: list[str]
    link_findings: list[LinkFinding]
    model_version: str


class HealthResponse(BaseModel):
    status: str
    modelLoaded: bool
    modelVersion: str


class OcrResponse(BaseModel):
    extracted_text: str
    signals: list[str]
    warning: str
