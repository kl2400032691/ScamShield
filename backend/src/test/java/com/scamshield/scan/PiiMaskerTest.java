package com.scamshield.scan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PiiMaskerTest {

    private final PiiMasker masker = new PiiMasker();

    @Test
    void masksUpiPhoneAndBankAccountBeforeStorage() {
        String raw = "Call +91 98765 43210 or send Rs 500 to scammer@okaxis or A/c 12345678901234.";
        PiiMasker.MaskResult result = masker.mask(raw);

        assertThat(result.maskedText())
                .doesNotContain("98765")
                .doesNotContain("scammer@okaxis")
                .doesNotContain("12345678901234")
                .contains("[PHONE]")
                .contains("[UPI_ID]")
                .contains("[ACCOUNT]");
        assertThat(result.maskedCount()).isEqualTo(3);
    }

    @Test
    void masksPhoneBasedUpiIdAsUpiTokenNotPhone() {
        String raw = "Pay to 9876543210@ybl now.";
        PiiMasker.MaskResult result = masker.mask(raw);

        assertThat(result.maskedText()).isEqualTo("Pay to [UPI_ID] now.");
        assertThat(result.maskedCount()).isEqualTo(1);
    }

    @Test
    void leavesShortAmountsOtpAndOfficialUrlsUntouched() {
        String raw = "482910 is your OTP for Rs 25000 on https://sbi.co.in in 2026.";
        PiiMasker.MaskResult result = masker.mask(raw);

        assertThat(result.maskedText()).isEqualTo(raw);
        assertThat(result.maskedCount()).isZero();
    }

    @Test
    void doesNotBreakUserinfoTrickUrlForLinkAnalyzer() {
        String raw = "Check https://sbi.co.in@evil.xyz immediately.";
        PiiMasker.MaskResult result = masker.mask(raw);

        assertThat(result.maskedText()).contains("https://sbi.co.in@evil.xyz");
    }
}
