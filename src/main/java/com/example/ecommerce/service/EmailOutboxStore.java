package com.example.ecommerce.service;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EmailOutboxStore {
    private final JdbcTemplate jdbc;

    @Transactional
    public List<QueuedEmail> claimDue() {
        LocalDateTime now = LocalDateTime.now();
        String claim = UUID.randomUUID().toString();
        return jdbc.query("""
                WITH picked AS (
                    SELECT id FROM email_outbox
                    WHERE (status = 'PENDING' AND attempts < 5 AND next_attempt_at <= ?)
                       OR (status = 'PROCESSING' AND claim_until <= ?)
                    ORDER BY next_attempt_at, id
                    FOR UPDATE SKIP LOCKED LIMIT 10
                )
                UPDATE email_outbox e SET status = 'PROCESSING', attempts = attempts + 1,
                    claim_token = ?, claim_until = ?
                FROM picked WHERE e.id = picked.id
                RETURNING e.id, e.event_key, e.recipient, e.subject, e.body, e.attempts
                """, (rs, row) -> new QueuedEmail(rs.getLong("id"), rs.getString("event_key"), rs.getString("recipient"),
                        rs.getString("subject"), rs.getString("body"), rs.getInt("attempts"), claim),
                Timestamp.valueOf(now), Timestamp.valueOf(now), claim, Timestamp.valueOf(now.plusMinutes(2)));
    }

    public void markSent(QueuedEmail email) {
        jdbc.update("UPDATE email_outbox SET status='SENT', sent_at=?, claim_token=NULL, claim_until=NULL, last_error=NULL "
                        + "WHERE id=? AND claim_token=?",
                Timestamp.valueOf(LocalDateTime.now()), email.id(), email.claim());
    }

    public void markFailed(QueuedEmail email, Exception error) {
        long waitMinutes = Math.min(1L << Math.min(email.attempts() - 1, 6), 60);
        // SMTP exceptions can contain credentials, server replies or message contents.
        String detail = error.getClass().getSimpleName();
        jdbc.update("UPDATE email_outbox SET status=?, next_attempt_at=?, last_error=?, "
                        + "claim_token=NULL, claim_until=NULL WHERE id=? AND claim_token=?",
                email.attempts() >= 5 ? "FAILED" : "PENDING",
                Timestamp.valueOf(LocalDateTime.now().plusMinutes(waitMinutes)), detail, email.id(), email.claim());
    }

    public record QueuedEmail(long id, String eventKey, String recipient, String subject, String body, int attempts, String claim) {}
}
