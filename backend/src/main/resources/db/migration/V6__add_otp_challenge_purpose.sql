ALTER TABLE email_otp_challenges
    ADD COLUMN purpose VARCHAR(30);

UPDATE email_otp_challenges
SET purpose = 'SIGNUP'
WHERE purpose IS NULL;

ALTER TABLE email_otp_challenges
    ALTER COLUMN purpose SET NOT NULL;

ALTER TABLE email_otp_challenges
    ADD CONSTRAINT chk_email_otp_challenge_purpose
    CHECK (purpose IN ('SIGNUP', 'PASSWORD_RESET'));