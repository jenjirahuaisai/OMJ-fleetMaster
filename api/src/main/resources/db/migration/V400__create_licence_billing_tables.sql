-- V400: licence and billing tables (Member 4). Run by Flyway as flyway_migrator.
-- licence_level already exists (V1). These tables hold financial data:
-- the API reads them only through views and writes them only through stored procedures.

-- ---------- Payment statuses (lookup) ----------
CREATE TABLE payment_status (
                                status_code  VARCHAR(20)  PRIMARY KEY,        -- OPEN, PAID, OVERDUE
                                description  VARCHAR(255) NOT NULL
);

-- ---------- Licence of a company ----------
-- One row per period a company holds a licence level (trial, paid, later upgrades).
CREATE TABLE company_licence (
                                 licence_id         INT AUTO_INCREMENT PRIMARY KEY,
                                 company_id         INT         NOT NULL,
                                 level_id           INT         NOT NULL,
                                 start_date         DATE        NOT NULL,
                                 end_date           DATE        NULL,           -- NULL = runs until changed or cancelled
                                 is_trial           BOOLEAN     NOT NULL DEFAULT FALSE,
                                 status             VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    -- Helper for "max one ACTIVE licence per company": equals company_id only while ACTIVE,
    -- otherwise NULL. UNIQUE allows many NULLs, so old licences don't count.
                                 active_company_id  INT AS (CASE WHEN status = 'ACTIVE' THEN company_id END) STORED,
                                 CONSTRAINT uq_licence_one_active UNIQUE (active_company_id),
                                 CONSTRAINT chk_licence_status CHECK (status IN ('ACTIVE', 'EXPIRED', 'CANCELLED')),
                                 CONSTRAINT chk_licence_dates  CHECK (end_date IS NULL OR end_date >= start_date),
                                 CONSTRAINT chk_licence_trial_end CHECK (is_trial = FALSE OR end_date IS NOT NULL),
                                 CONSTRAINT fk_licence_company FOREIGN KEY (company_id)
                                     REFERENCES company (company_id) ON DELETE RESTRICT,
                                 CONSTRAINT fk_licence_level FOREIGN KEY (level_id)
                                     REFERENCES licence_level (level_id) ON DELETE RESTRICT
);

-- ---------- Monthly invoices ----------
-- amount and discount_amount are stored, not calculated: an invoice is a historical document.
-- If prices change later, old invoices must still show what was actually charged.
CREATE TABLE invoice (
                         invoice_id       INT AUTO_INCREMENT PRIMARY KEY,
                         invoice_number   VARCHAR(20)   NOT NULL UNIQUE,   -- e.g. FM-2026-000001
                         company_id       INT           NOT NULL,
                         licence_id       INT           NOT NULL,
                         invoice_date     DATE          NOT NULL,
                         period_start     DATE          NOT NULL,
                         period_end       DATE          NOT NULL,
                         due_date         DATE          NOT NULL,
                         amount           DECIMAL(10,2) NOT NULL,          -- to pay, after discount
                         discount_amount  DECIMAL(10,2) NOT NULL DEFAULT 0.00,
                         status_code      VARCHAR(20)   NOT NULL DEFAULT 'OPEN',
                         paid_at          DATETIME      NULL,
                         CONSTRAINT uq_invoice_licence_period UNIQUE (licence_id, period_start),  -- one invoice per month
                         CONSTRAINT chk_invoice_amount   CHECK (amount >= 0),
                         CONSTRAINT chk_invoice_discount CHECK (discount_amount >= 0),
                         CONSTRAINT chk_invoice_period   CHECK (period_end >= period_start),
                         CONSTRAINT chk_invoice_due      CHECK (due_date >= invoice_date),
                         CONSTRAINT fk_invoice_company FOREIGN KEY (company_id)
                             REFERENCES company (company_id) ON DELETE RESTRICT,
                         CONSTRAINT fk_invoice_licence FOREIGN KEY (licence_id)
                             REFERENCES company_licence (licence_id) ON DELETE RESTRICT,
                         CONSTRAINT fk_invoice_status FOREIGN KEY (status_code)
                             REFERENCES payment_status (status_code) ON DELETE RESTRICT
);

-- ---------- Invitations between companies ----------
-- Who invited whom, and the status and validity period of that link.
CREATE TABLE company_invitation (
                                    invitation_id        INT AUTO_INCREMENT PRIMARY KEY,
                                    inviting_company_id  INT          NOT NULL,
                                    invited_email        VARCHAR(255) NOT NULL,
                                    invited_company_id   INT          NULL,           -- known once the invited company has registered
                                    sent_at              DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                    accepted_at          DATETIME     NULL,
                                    valid_until          DATE         NOT NULL,
                                    status               VARCHAR(20)  NOT NULL DEFAULT 'SENT',
                                    CONSTRAINT uq_invitation_once UNIQUE (inviting_company_id, invited_email),
                                    CONSTRAINT chk_invitation_status
                                        CHECK (status IN ('SENT', 'ACCEPTED', 'ACTIVATED', 'EXPIRED', 'CANCELLED')),
                                    CONSTRAINT chk_invitation_accepted CHECK (accepted_at IS NULL OR accepted_at >= sent_at),
                                    CONSTRAINT fk_invitation_inviting FOREIGN KEY (inviting_company_id)
                                        REFERENCES company (company_id) ON DELETE RESTRICT,
                                    CONSTRAINT fk_invitation_invited FOREIGN KEY (invited_company_id)
                                        REFERENCES company (company_id) ON DELETE RESTRICT
);

-- ---------- The invitation discount ----------
-- PRIMARY KEY = company_id: a second discount for the same company is impossible,
-- so the database itself enforces "each company can only receive this discount once".
CREATE TABLE licence_discount (
                                  company_id     INT          PRIMARY KEY,
                                  invitation_id  INT          NOT NULL,
                                  percentage     DECIMAL(5,2) NOT NULL,
                                  valid_from     DATE         NOT NULL,
                                  valid_to       DATE         NOT NULL,
                                  activated_at   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                  CONSTRAINT chk_discount_percentage CHECK (percentage > 0 AND percentage <= 100),
                                  CONSTRAINT chk_discount_period     CHECK (valid_to >= valid_from),
                                  CONSTRAINT fk_discount_company FOREIGN KEY (company_id)
                                      REFERENCES company (company_id) ON DELETE RESTRICT,
                                  CONSTRAINT fk_discount_invitation FOREIGN KEY (invitation_id)
                                      REFERENCES company_invitation (invitation_id) ON DELETE RESTRICT
);