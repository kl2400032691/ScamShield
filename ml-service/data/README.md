# ScamShield ML Data Provenance & Limitations

## 1. Real Dataset: UCI SMS Spam Collection
- **Source:** UCI Machine Learning Repository (Dataset ID 228)
  - Download URL: `https://archive.ics.uci.edu/static/public/228/sms+spam+collection.zip`
  - Citation: Almeida, T.A., Gómez Hidalgo, J.M., Yamakami, A. (2011). *Contributions to the Study of SMS Spam Filtering: New Collection and Results.*
- **Format:** Tab-separated text file (`label<TAB>message`), labels `ham` (legitimate) and `spam`.
- **Important limitations (MUST know for interviews):**
  1. **Spam ≠ Scam:** Spam includes harmless promotional ads and marketing blasts; many modern scams (e.g., UPI collect fraud, fake KYC updates, digital arrest threats) look like urgent service alerts instead of classic promotional spam.
  2. **English only:** The UCI dataset contains English SMS messages (mostly UK/Singapore style from 2011). It does not represent Hindi, Telugu, or Hinglish/Tanglish phrasing.
  3. **Duplicates:** The raw file contains repeated messages. `train_and_eval.py` deduplicates messages **before** the stratified 80/20 split so identical messages never leak between train and test sets.

## 2. Synthetic India-Specific Dataset (`synthetic/india_examples.csv`)
- **Purpose:** Sanity-check the **hybrid detector** (ML + India-specific rules + static link analyzer) on modern Indian scam patterns and genuine Indian bank/college alerts.
- **Labelled clearly:** Every row has `source=synthetic`.
- **Strict evaluation rule:** Synthetic examples are **NEVER** mixed into the UCI real-data test score. In `evaluation_report.md`, real-data metrics and synthetic sanity-check metrics are reported in separate tables.
- **Not a benchmark claim:** Because the synthetic set is small and hand-written, its numbers show rule coverage — not real-world generalization accuracy.
