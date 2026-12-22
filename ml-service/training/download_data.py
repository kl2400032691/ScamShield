"""Download the public UCI SMS Spam Collection dataset.

Source: https://archive.ics.uci.edu/static/public/228/sms+spam+collection.zip
Note:
- This dataset is English-only and contains SMS spam (marketing/promotional)
  as well as some scams. Spam is NOT the same thing as scam.
- We store the extracted file under ml-service/data/raw/SMSSpamCollection.
"""

from pathlib import Path
import urllib.request
import zipfile

DATA_URL = "https://archive.ics.uci.edu/static/public/228/sms+spam+collection.zip"
RAW_DIR = Path(__file__).resolve().parent.parent / "data" / "raw"
ZIP_PATH = RAW_DIR / "sms_spam_collection.zip"
TARGET_FILE = RAW_DIR / "SMSSpamCollection"


def download_dataset() -> Path:
    RAW_DIR.mkdir(parents=True, exist_ok=True)
    if TARGET_FILE.exists() and TARGET_FILE.stat().st_size > 100_000:
        print(f"Dataset already present at: {TARGET_FILE}")
        return TARGET_FILE

    print(f"Downloading UCI SMS Spam Collection from {DATA_URL} ...")
    urllib.request.urlretrieve(DATA_URL, ZIP_PATH)

    with zipfile.ZipFile(ZIP_PATH, "r") as zf:
        zf.extractall(RAW_DIR)

    if not TARGET_FILE.exists():
        raise FileNotFoundError(
            f"Expected {TARGET_FILE} after extracting archive, but it was not found."
        )

    line_count = sum(1 for _ in TARGET_FILE.open("r", encoding="utf-8", errors="ignore"))
    print(f"Extracted {TARGET_FILE} ({line_count} lines).")
    return TARGET_FILE


if __name__ == "__main__":
    download_dataset()
