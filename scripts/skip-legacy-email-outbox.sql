-- Run ONCE with every backend instance stopped, before enabling real SMTP.
-- Run with psql -v ON_ERROR_STOP=1. Never run automatically on application startup.
BEGIN;
LOCK TABLE email_outbox IN EXCLUSIVE MODE;
UPDATE email_outbox
SET status = 'SKIPPED', claim_token = NULL, claim_until = NULL,
    last_error = 'Skipped during migration from local mail testing to real SMTP'
WHERE status IN ('PENDING', 'PROCESSING', 'FAILED');
COMMIT;
