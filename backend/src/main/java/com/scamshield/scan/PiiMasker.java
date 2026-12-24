package com.scamshield.scan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Masks sensitive personal data BEFORE text is stored in PostgreSQL
 * or sent to any external service (FastAPI ML or optional Gemini API).
 *
 * Redacts:
 * 1. UPI IDs       -> [UPI_ID]   (e.g. rahul@okaxis, 9876543210@ybl)
 * 2. Phone numbers -> [PHONE]    (e.g. +91 98765 43210, 9876543210, 09876543210)
 * 3. Bank accounts -> [ACCOUNT]  (9-18 digits, excluding money amounts like Rs 25000)
 *
 * Ordering matters: UPI IDs are masked FIRST so "9876543210@paytm" becomes
 * "[UPI_ID]" instead of "[PHONE]@paytm".
 */
@Component
public class PiiMasker {

    // UPI IDs look like user@handle where handle has NO dot (e.g. @okaxis, @ybl, @paytm).
    // Checking (?<!/) avoids matching URL userinfo tricks like https://sbi.co.in@evil.xyz.
    private static final Pattern UPI_ID_PATTERN = Pattern.compile(
            "(?i)(?<![/@\\w])[a-z0-9._-]{2,}@(?!localhost\\b)[a-z][a-z0-9]{1,20}(?![.\\w])"
    );

    // Indian mobile numbers: optional +91 / 91 / 0 prefix followed by 10 digits starting 6-9.
    private static final Pattern INDIAN_PHONE_PATTERN = Pattern.compile(
            "(?<!\\d)(?:(?:\\+?91|0)[\\s-]?)?[6-9]\\d{4}[\\s-]?\\d{5}(?!\\d)"
    );

    // Bank account numbers: 9 to 18 digits (allowing optional single space/hyphen grouping).
    // Negative lookbehind avoids masking short currency values or URL path tokens handled later.
    private static final Pattern ACCOUNT_NUMBER_PATTERN = Pattern.compile(
            "(?<!\\d)\\d{9,18}(?!\\d)|(?<!\\d)\\d{4}[\\s-]\\d{4}[\\s-]\\d{4}(?:[\\s-]\\d{4})?(?!\\d)"
    );

    public MaskResult mask(String rawText) {
        if (rawText == null || rawText.isEmpty()) {
            return new MaskResult("", 0);
        }

        int totalMasked = 0;

        // 1. Mask UPI IDs first
        ReplacementResult step1 = replaceAndCount(rawText, UPI_ID_PATTERN, "[UPI_ID]");
        totalMasked += step1.count();

        // 2. Mask Indian mobile numbers
        ReplacementResult step2 = replaceAndCount(step1.text(), INDIAN_PHONE_PATTERN, "[PHONE]");
        totalMasked += step2.count();

        // 3. Mask bank account / card-like 9-18 digit numbers
        ReplacementResult step3 = replaceAndCount(step2.text(), ACCOUNT_NUMBER_PATTERN, "[ACCOUNT]");
        totalMasked += step3.count();

        return new MaskResult(step3.text(), totalMasked);
    }

    private ReplacementResult replaceAndCount(String input, Pattern pattern, String token) {
        Matcher matcher = pattern.matcher(input);
        StringBuilder sb = new StringBuilder();
        int count = 0;
        while (matcher.find()) {
            matcher.appendReplacement(sb, Matcher.quoteReplacement(token));
            count++;
        }
        matcher.appendTail(sb);
        return new ReplacementResult(sb.toString(), count);
    }

    private record ReplacementResult(String text, int count) {}

    public record MaskResult(String maskedText, int maskedCount) {}
}
