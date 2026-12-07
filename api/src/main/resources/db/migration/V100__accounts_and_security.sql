-- Member 1: accounts and security.
-- Verification tokens are stored as SHA-256 hashes so a database leak cannot activate accounts.

ALTER TABLE user_account
    ADD COLUMN failed_login_attempts INT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_failed_login_attempts CHECK (failed_login_attempts >= 0);

CREATE TABLE email_verification_token (
    token_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    token_hash     CHAR(64)     NOT NULL UNIQUE,
    user_id        INT          NOT NULL,
    expires_at     DATETIME     NOT NULL,
    used_at        DATETIME     NULL,
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verification_user FOREIGN KEY (user_id)
        REFERENCES user_account (user_id) ON DELETE CASCADE
);

CREATE INDEX idx_verification_user ON email_verification_token (user_id);
CREATE INDEX idx_verification_expiry ON email_verification_token (expires_at);

-- The runtime account receives DML rights only; schema changes remain Flyway-only.
GRANT SELECT, INSERT, UPDATE ON fleetmaster.company TO 'api_user_account'@'%';
GRANT SELECT ON fleetmaster.app_role TO 'api_user_account'@'%';
GRANT SELECT, INSERT, UPDATE ON fleetmaster.user_account TO 'api_user_account'@'%';
GRANT SELECT, INSERT, UPDATE, DELETE ON fleetmaster.email_verification_token TO 'api_user_account'@'%';
