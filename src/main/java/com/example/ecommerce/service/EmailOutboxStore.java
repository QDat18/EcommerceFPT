package com.example.ecommerce.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailOutboxStore {
    private final JdbcTemplate jdbc;
    @org.springframework.beans.factory.annotation.Value("${app.notification.backoff-base:1m}")
    private java.time.Duration backoffBase = java.time.Duration.ofMinutes(1);

    @Transactional
    public List<QueuedEmail> claimDue() {
        LocalDateTime now = LocalDateTime.now();
        String claim = UUID.randomUUID().toString();
        jdbc.update("""
                UPDATE email_outbox SET status='FAILED', claim_token=NULL, claim_until=NULL,
                    last_error=COALESCE(last_error, 'Delivery lease expired after maximum attempts')
                WHERE status='PROCESSING' AND attempts >= 5 AND claim_until <= ?
                """, Timestamp.valueOf(now));
        List<QueuedEmail> batch = jdbc.query("""
                WITH picked AS (
                    SELECT id FROM email_outbox
                    WHERE (status = 'PENDING' AND attempts < 5 AND next_attempt_at <= ?)
                       OR (status = 'PROCESSING' AND attempts < 5 AND claim_until <= ?)
                    ORDER BY id
                    FOR UPDATE SKIP LOCKED LIMIT 50
                )
                UPDATE email_outbox e SET status = 'PROCESSING',
                    claim_token = ?, claim_until = ?
                FROM picked WHERE e.id = picked.id
                RETURNING e.id, e.event_key, e.recipient, e.subject, e.body, e.attempts, e.template
                """, (rs, row) -> new QueuedEmail(rs.getLong("id"), rs.getString("event_key"), rs.getString("recipient"),
                        rs.getString("subject"), rs.getString("body"), rs.getInt("attempts") + 1, claim, rs.getString("template")),
                Timestamp.valueOf(now), Timestamp.valueOf(now), claim, Timestamp.valueOf(now.plusMinutes(30)));
        // PostgreSQL UPDATE RETURNING does not preserve the picked rows' ordering.
        batch.sort(java.util.Comparator.comparingLong(QueuedEmail::id));
        return batch;
    }

    public void markSent(QueuedEmail email) {
        jdbc.update("UPDATE email_outbox SET status='SENT', sent_at=?, claim_token=NULL, claim_until=NULL, last_error=NULL "
                        + "WHERE id=? AND claim_token=?",
                Timestamp.valueOf(LocalDateTime.now()), email.id(), email.claim());
    }

    public void markFailed(QueuedEmail email, Exception error) {
        long waitMinutes = Math.min(1L << Math.min(email.attempts() - 1, 6), 60);
        // SMTP exceptions can contain credentials, server replies or message contents.
        String detail = error.getClass().getSimpleName() + ": " + error.getMessage();
        if (detail.length() > 1000) detail = detail.substring(0, 995) + "...";

        String newStatus = email.attempts() >= 5 ? "FAILED" : "PENDING";

        jdbc.update("UPDATE email_outbox SET status=?, attempts=?, next_attempt_at=?, last_error=?, "
                        + "claim_token=NULL, claim_until=NULL WHERE id=? AND claim_token=?",
                newStatus, email.attempts(),
                Timestamp.valueOf(LocalDateTime.now().plus(backoffBase.multipliedBy(1L << Math.min(email.attempts()-1,6)))), detail, email.id(), email.claim());

        if ("FAILED".equals(newStatus)) {
            log.warn("Email {} exhausted its delivery attempts", email.id());
        }
    }

    // --- Admin PO Methods ---

    public List<AdminEmailDto> listAdminEmails(String status, int limit, int offset) {
        String sql = "SELECT id, event_key, recipient, subject, status, attempts, next_attempt_at, sent_at, last_error, created_at "
                   + "FROM email_outbox "
                   + (status != null && !status.isEmpty() ? "WHERE status = ? " : "")
                   + "ORDER BY created_at DESC LIMIT ? OFFSET ?";

        if (status != null && !status.isEmpty()) {
            return jdbc.query(sql, adminEmailRowMapper(), status, limit, offset);
        } else {
            return jdbc.query(sql, adminEmailRowMapper(), limit, offset);
        }
    }

    public Map<String, Long> countEmailStats() {
        String sql = "SELECT status, count(*) FROM email_outbox GROUP BY status";
        Map<String, Long> stats = new HashMap<>();
        jdbc.query(sql, rs -> {
            stats.put(rs.getString(1), rs.getLong(2));
        });
        return stats;
    }


    @Transactional
    public void resend(long id) {
        int count=jdbc.update("UPDATE email_outbox SET status='PENDING', attempts=0, next_attempt_at=?, claim_token=NULL, claim_until=NULL, last_error=NULL WHERE id=? AND status='FAILED'",
                Timestamp.valueOf(LocalDateTime.now()),id);
        if(count==0) {
            Long exists=jdbc.queryForObject("SELECT count(*) FROM email_outbox WHERE id=?",Long.class,id);
            if(exists==null || exists==0) throw new com.example.ecommerce.exception.ResourceNotFoundException("Không tìm thấy email");
            throw new com.example.ecommerce.exception.BusinessRuleException(org.springframework.http.HttpStatus.CONFLICT,"EMAIL_NOT_RESENDABLE","Chỉ gửi lại email FAILED");
        }
    }
    public void forceRetry(long id) { resend(id); }

    public void cancel(long id) {
        jdbc.update("UPDATE email_outbox SET status='CANCELLED', claim_token=NULL, claim_until=NULL WHERE id=?", id);
    }

    public void updateRecipient(long id, String newRecipient) {
        jdbc.update("UPDATE email_outbox SET recipient=? WHERE id=?", newRecipient, id);
    }

    public void queueTestEmail(String recipient) {
        queueEmail(recipient, "Test Mail from Admin", "Xin chào, đây là email test gửi từ Admin Dashboard.", "test-" + UUID.randomUUID());
    }

    public void queueEmail(String recipient, String subject, String body, String eventKey) {
        jdbc.update("INSERT INTO email_outbox (event_key, recipient, subject, body, status, attempts, next_attempt_at, created_at) "
                        + "VALUES (?, ?, ?, ?, 'PENDING', 0, ?, ?)",
                eventKey, recipient, subject, body,
                Timestamp.valueOf(LocalDateTime.now()), Timestamp.valueOf(LocalDateTime.now()));
    }

    private org.springframework.jdbc.core.RowMapper<AdminEmailDto> adminEmailRowMapper() {
        return (rs, rowNum) -> new AdminEmailDto(
                rs.getLong("id"),
                rs.getString("event_key"),
                rs.getString("recipient"),
                rs.getString("subject"),
                rs.getString("status"),
                rs.getInt("attempts"),
                rs.getTimestamp("next_attempt_at") != null ? rs.getTimestamp("next_attempt_at").toLocalDateTime() : null,
                rs.getTimestamp("sent_at") != null ? rs.getTimestamp("sent_at").toLocalDateTime() : null,
                rs.getString("last_error"),
                rs.getTimestamp("created_at") != null ? rs.getTimestamp("created_at").toLocalDateTime() : null
        );
    }

    public record AdminEmailDto(long id, String eventKey, String recipient, String subject, String status, int attempts,
                               LocalDateTime nextAttemptAt, LocalDateTime sentAt, String lastError, LocalDateTime createdAt) {}

    public record QueuedEmail(long id, String eventKey, String recipient, String subject, String body, int attempts, String claim, String template) {
        public QueuedEmail(long id,String eventKey,String recipient,String subject,String body,int attempts,String claim) {
            this(id,eventKey,recipient,subject,body,attempts,claim,"LEGACY");
        }
    }
}
