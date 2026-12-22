# ScamShield ML Evaluation Report

- **Model version:** `tfidf-lr-v1`
- **Trained at (UTC):** `2026-12-22T11:32:19.959903+00:00`
- **Algorithm:** `TfidfVectorizer(ngram_range=(1,2), min_df=2, max_features=15000, sublinear_tf=True, stop_words="english")` + `LogisticRegression(max_iter=1000, class_weight="balanced")`

> **Honesty & Data Limitations:**
> 1. The primary benchmark below uses **only** the public **UCI SMS Spam Collection** (English only).
> 2. **Spam is not the same as scam** — promotional spam differs from modern Indian UPI/KYC/digital-arrest fraud.
> 3. Synthetic India-specific examples are **strictly excluded** from the real-data test score and shown separately below only as a hybrid rule-coverage sanity check.

---

## 1. Real-Data Test Score (UCI SMS Spam Collection, held-out 20%)

- Raw rows loaded: **5572**
- Unique messages after deduplication (prevents train/test leakage): **5158** (removed **414** exact duplicates)
- Train split (80%, stratified): **4126** (`ham`: 3612, `spam`: 514)
- Test split (20%, stratified): **1032** (`ham`: 904, `spam`: 128)

| Metric | Value |
|---|---|
| Precision (spam class) | **0.9084** |
| Recall (spam class) | **0.9297** |
| F1 Score (spam class) | **0.9189** |
| Accuracy | **0.9797** |
| ROC-AUC | **0.9914** |

### Confusion Matrix (Real Test Split, threshold = 0.50)

| Actual \ Predicted | Predicted Ham (0) | Predicted Spam (1) |
|---|---|---|
| **Actual Ham (0)** | TN = **892** | FP = **12** |
| **Actual Spam (1)** | FN = **9** | TP = **119** |

---

## 2. Separate Sanity Check: Synthetic India-Specific Examples (`source=synthetic`)

These **36** hand-written messages are **NOT** part of the real-data score above. They test whether adding India-specific rules and static link analysis catches modern scams (KYC, UPI PIN, electricity cut, Telegram jobs, fake police threats) while avoiding false alarms on genuine bank alerts.

| System | Precision | Recall | F1 | TN | FP | FN | TP |
|---|---|---|---|---|---|---|---|
| ML only (UCI model, threshold 0.50) | 0.8462 | 0.5500 | 0.6667 | 14 | 2 | 9 | 11 |
| Hybrid (ML + Rules + Link Analyzer; `SUSPICIOUS` or `LIKELY_SCAM` = flagged) | 1.0000 | 1.0000 | 1.0000 | 16 | 0 | 0 | 20 |

### Misclassified Synthetic Examples (Hybrid)
- None on this small synthetic sanity-check set.
