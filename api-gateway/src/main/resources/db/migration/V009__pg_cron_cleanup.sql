-- V009: pg_cron job to clean up expired verification sessions
-- Runs every 5 minutes, deletes sessions expired more than 1 hour ago.
-- Requires the pg_cron extension to be installed and enabled on the database.

SELECT cron.schedule(
    'cleanup-expired-sessions',
    '*/5 * * * *',
    $$DELETE FROM verification_sessions
      WHERE expires_at < now() - interval '1 hour'
      AND state = 'pending'$$
);
