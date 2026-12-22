"""Train and evaluate the TF-IDF + Logistic Regression model for ScamShield.

Evaluation Integrity Rules:
1. Train and test the ML model ONLY on the real public UCI SMS Spam Collection.
2. Deduplicate exact messages BEFORE splitting so identical SMS rows cannot
   leak from the training set into the test set.
3. Synthetic India-specific examples (data/synthetic/india_examples.csv) are
   strictly EXCLUDED from the real-data test score. We evaluate the full hybrid
   detector on them in a SEPARATE sanity-check section.
4. Every number written to evaluation_report.md comes directly from running
   this script — nothing is ever hard-coded or invented.
"""

from datetime import datetime, timezone
import json
from pathlib import Path
import sys

import joblib
import pandas as pd
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import (
    accuracy_score,
    confusion_matrix,
    f1_score,
    precision_score,
    recall_score,
    roc_auc_score,
)
from sklearn.model_selection import train_test_split
from sklearn.pipeline import Pipeline

# Allow importing app.* when running this script directly from ml-service/
SERVICE_ROOT = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(SERVICE_ROOT))

from app.detector import analyze_message  # noqa: E402

RAW_FILE = SERVICE_ROOT / "data" / "raw" / "SMSSpamCollection"
SYNTHETIC_FILE = SERVICE_ROOT / "data" / "synthetic" / "india_examples.csv"
MODELS_DIR = SERVICE_ROOT / "models"
MODEL_PATH = MODELS_DIR / "spam_tfidf_lr.joblib"
META_PATH = MODELS_DIR / "model_meta.json"
REPORT_PATH = Path(__file__).resolve().parent / "evaluation_report.md"

MODEL_VERSION = "tfidf-lr-v1"


def load_uci_dataset(path: Path) -> tuple[pd.DataFrame, int, int]:
    """Load tab-separated UCI SMS Spam Collection and deduplicate exact texts."""
    if not path.exists():
        raise FileNotFoundError(
            f"Real dataset not found at {path}. Run training/download_data.py first."
        )

    df = pd.read_csv(
        path,
        sep="\t",
        header=None,
        names=["label", "text"],
        encoding="utf-8",
        on_bad_lines="skip",
    )
    raw_count = len(df)
    df = df.dropna(subset=["label", "text"])
    df["label"] = df["label"].str.strip().str.lower()
    df["text"] = df["text"].astype(str).str.strip()
    df = df[df["label"].isin(["ham", "spam"])]

    # Remove exact duplicate messages so train and test sets have no overlap.
    df = df.drop_duplicates(subset=["text"]).reset_index(drop=True)
    df["target"] = (df["label"] == "spam").astype(int)
    dedup_count = len(df)
    return df, raw_count, dedup_count


def build_pipeline() -> Pipeline:
    """Create a simple, explainable TF-IDF + Logistic Regression pipeline."""
    return Pipeline(
        steps=[
            (
                "tfidf",
                TfidfVectorizer(
                    lowercase=True,
                    ngram_range=(1, 2),      # unigrams + bigrams catch phrases like "urgent call"
                    min_df=2,                # ignore typos appearing only once
                    max_features=15000,      # keeps memory small & model fast
                    sublinear_tf=True,       # dampens repeated words in one message
                    stop_words="english",
                ),
            ),
            (
                "clf",
                LogisticRegression(
                    max_iter=1000,
                    class_weight="balanced",  # handles ~13% spam vs ~87% ham imbalance
                    random_state=42,
                ),
            ),
        ]
    )


def evaluate_synthetic_hybrid(pipeline: Pipeline) -> dict:
    """Run a SEPARATE sanity check on clearly labelled synthetic India examples."""
    syn_df = pd.read_csv(SYNTHETIC_FILE)
    assert (syn_df["source"] == "synthetic").all(), "Expected all rows marked synthetic."

    y_true = (syn_df["label"] == "scam").astype(int).tolist()
    y_pred_ml = []
    y_pred_hybrid = []
    misclassified = []

    for row in syn_df.itertuples(index=False):
        ml_prob = float(pipeline.predict_proba([row.text])[0][1])
        y_pred_ml.append(1 if ml_prob >= 0.5 else 0)

        result = analyze_message(row.text, model=pipeline, model_version=MODEL_VERSION)
        # Treat SUSPICIOUS or LIKELY_SCAM as flagged for binary sanity-check comparison.
        hybrid_flag = 1 if result.verdict in ("SUSPICIOUS", "LIKELY_SCAM") else 0
        y_pred_hybrid.append(hybrid_flag)

        expected_flag = 1 if row.label == "scam" else 0
        if hybrid_flag != expected_flag:
            misclassified.append((row.label, result.verdict, result.risk_score, row.text))

    return {
        "count": len(syn_df),
        "ml_only": _compute_metrics(y_true, y_pred_ml),
        "hybrid": _compute_metrics(y_true, y_pred_hybrid),
        "misclassified": misclassified,
    }


def _compute_metrics(y_true, y_pred, y_prob=None) -> dict:
    tn, fp, fn, tp = confusion_matrix(y_true, y_pred, labels=[0, 1]).ravel()
    metrics = {
        "precision": round(float(precision_score(y_true, y_pred, zero_division=0)), 4),
        "recall": round(float(recall_score(y_true, y_pred, zero_division=0)), 4),
        "f1": round(float(f1_score(y_true, y_pred, zero_division=0)), 4),
        "accuracy": round(float(accuracy_score(y_true, y_pred)), 4),
        "tn": int(tn),
        "fp": int(fp),
        "fn": int(fn),
        "tp": int(tp),
    }
    if y_prob is not None:
        metrics["roc_auc"] = round(float(roc_auc_score(y_true, y_prob)), 4)
    return metrics


def write_report(
    raw_count: int,
    dedup_count: int,
    train_df: pd.DataFrame,
    test_df: pd.DataFrame,
    real_metrics: dict,
    syn_results: dict,
    trained_at: str,
) -> None:
    cm = real_metrics
    syn_ml = syn_results["ml_only"]
    syn_hy = syn_results["hybrid"]

    mis_lines = (
        "\n".join(
            f"- Expected `{lbl}`, got `{verd}` (score `{score}`): `{txt}`"
            for lbl, verd, score, txt in syn_results["misclassified"]
        )
        or "- None on this small synthetic sanity-check set."
    )

    report = f"""# ScamShield ML Evaluation Report

- **Model version:** `{MODEL_VERSION}`
- **Trained at (UTC):** `{trained_at}`
- **Algorithm:** `TfidfVectorizer(ngram_range=(1,2), min_df=2, max_features=15000, sublinear_tf=True, stop_words="english")` + `LogisticRegression(max_iter=1000, class_weight="balanced")`

> **Honesty & Data Limitations:**
> 1. The primary benchmark below uses **only** the public **UCI SMS Spam Collection** (English only).
> 2. **Spam is not the same as scam** — promotional spam differs from modern Indian UPI/KYC/digital-arrest fraud.
> 3. Synthetic India-specific examples are **strictly excluded** from the real-data test score and shown separately below only as a hybrid rule-coverage sanity check.

---

## 1. Real-Data Test Score (UCI SMS Spam Collection, held-out 20%)

- Raw rows loaded: **{raw_count}**
- Unique messages after deduplication (prevents train/test leakage): **{dedup_count}** (removed **{raw_count - dedup_count}** exact duplicates)
- Train split (80%, stratified): **{len(train_df)}** (`ham`: {int((train_df['target']==0).sum())}, `spam`: {int((train_df['target']==1).sum())})
- Test split (20%, stratified): **{len(test_df)}** (`ham`: {int((test_df['target']==0).sum())}, `spam`: {int((test_df['target']==1).sum())})

| Metric | Value |
|---|---|
| Precision (spam class) | **{cm['precision']:.4f}** |
| Recall (spam class) | **{cm['recall']:.4f}** |
| F1 Score (spam class) | **{cm['f1']:.4f}** |
| Accuracy | **{cm['accuracy']:.4f}** |
| ROC-AUC | **{cm['roc_auc']:.4f}** |

### Confusion Matrix (Real Test Split, threshold = 0.50)

| Actual \\ Predicted | Predicted Ham (0) | Predicted Spam (1) |
|---|---|---|
| **Actual Ham (0)** | TN = **{cm['tn']}** | FP = **{cm['fp']}** |
| **Actual Spam (1)** | FN = **{cm['fn']}** | TP = **{cm['tp']}** |

---

## 2. Separate Sanity Check: Synthetic India-Specific Examples (`source=synthetic`)

These **{syn_results['count']}** hand-written messages are **NOT** part of the real-data score above. They test whether adding India-specific rules and static link analysis catches modern scams (KYC, UPI PIN, electricity cut, Telegram jobs, fake police threats) while avoiding false alarms on genuine bank alerts.

| System | Precision | Recall | F1 | TN | FP | FN | TP |
|---|---|---|---|---|---|---|---|
| ML only (UCI model, threshold 0.50) | {syn_ml['precision']:.4f} | {syn_ml['recall']:.4f} | {syn_ml['f1']:.4f} | {syn_ml['tn']} | {syn_ml['fp']} | {syn_ml['fn']} | {syn_ml['tp']} |
| Hybrid (ML + Rules + Link Analyzer; `SUSPICIOUS` or `LIKELY_SCAM` = flagged) | {syn_hy['precision']:.4f} | {syn_hy['recall']:.4f} | {syn_hy['f1']:.4f} | {syn_hy['tn']} | {syn_hy['fp']} | {syn_hy['fn']} | {syn_hy['tp']} |

### Misclassified Synthetic Examples (Hybrid)
{mis_lines}
"""
    REPORT_PATH.write_text(report, encoding="utf-8")


def main() -> None:
    trained_at = datetime.now(timezone.utc).isoformat()
    df, raw_count, dedup_count = load_uci_dataset(RAW_FILE)

    train_df, test_df = train_test_split(
        df,
        test_size=0.2,
        stratify=df["target"],
        random_state=42,
    )

    pipeline = build_pipeline()
    pipeline.fit(train_df["text"], train_df["target"])

    y_prob = pipeline.predict_proba(test_df["text"])[:, 1]
    y_pred = (y_prob >= 0.5).astype(int)
    real_metrics = _compute_metrics(test_df["target"], y_pred, y_prob)

    MODELS_DIR.mkdir(parents=True, exist_ok=True)
    joblib.dump(pipeline, MODEL_PATH)

    meta = {
        "model_version": MODEL_VERSION,
        "trained_at": trained_at,
        "dataset": "UCI SMS Spam Collection (deduplicated, English-only)",
        "raw_rows": raw_count,
        "dedup_rows": dedup_count,
        "train_rows": len(train_df),
        "test_rows": len(test_df),
        "real_test_metrics": real_metrics,
    }
    META_PATH.write_text(json.dumps(meta, indent=2), encoding="utf-8")

    syn_results = evaluate_synthetic_hybrid(pipeline)
    write_report(raw_count, dedup_count, train_df, test_df, real_metrics, syn_results, trained_at)

    print("=== REAL UCI TEST SET (deduplicated 80/20 split) ===")
    print(json.dumps(real_metrics, indent=2))
    print("\n=== SEPARATE SYNTHETIC INDIA SANITY CHECK (NOT in real test score) ===")
    print("ML-only :", json.dumps(syn_results["ml_only"]))
    print("Hybrid  :", json.dumps(syn_results["hybrid"]))
    print(f"\nSaved model  -> {MODEL_PATH}")
    print(f"Saved report -> {REPORT_PATH}")


if __name__ == "__main__":
    main()
