-- Regras configuráveis sem alterar código (matriz de prioridade, prazos de SLA e surto),
-- nível de urgência declarado na triagem e tokens de redefinição de senha.

-- Prazos de SLA por prioridade. A janela de cobertura ainda é aplicada pelo código
-- (P1 24/7; P2/P3 seg-sáb 8h-18h; P4 seg-sex 8h-18h); "coverage" é apenas descritivo.
CREATE TABLE sla_policy (
    priority    VARCHAR(2)   PRIMARY KEY CHECK (priority IN ('P1', 'P2', 'P3', 'P4')),
    tmr_minutes INTEGER      NOT NULL CHECK (tmr_minutes > 0),
    tms_minutes INTEGER      NOT NULL CHECK (tms_minutes > 0),
    coverage    VARCHAR(60)  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by  VARCHAR(255)
);

INSERT INTO sla_policy (priority, tmr_minutes, tms_minutes, coverage) VALUES
    ('P1', 15,  120,  '24/7'),
    ('P2', 30,  360,  'Seg-Sáb, 8h-18h'),
    ('P3', 120, 1440, 'Seg-Sáb, 8h-18h'),
    ('P4', 240, 4320, 'Seg-Sex, 8h-18h');

-- Matriz severidade x urgência -> prioridade (RN03/RN04).
-- Com urgência MEDIUM o resultado é igual à regra anterior (S1->P1 ... S4->P4).
CREATE TABLE priority_matrix (
    id         BIGSERIAL    PRIMARY KEY,
    severity   VARCHAR(2)   NOT NULL CHECK (severity IN ('S1', 'S2', 'S3', 'S4')),
    urgency    VARCHAR(10)  NOT NULL CHECK (urgency IN ('HIGH', 'MEDIUM', 'LOW')),
    priority   VARCHAR(2)   NOT NULL CHECK (priority IN ('P1', 'P2', 'P3', 'P4')),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by VARCHAR(255),
    CONSTRAINT uq_priority_matrix_cell UNIQUE (severity, urgency)
);

INSERT INTO priority_matrix (severity, urgency, priority) VALUES
    ('S1', 'HIGH', 'P1'), ('S1', 'MEDIUM', 'P1'), ('S1', 'LOW', 'P2'),
    ('S2', 'HIGH', 'P1'), ('S2', 'MEDIUM', 'P2'), ('S2', 'LOW', 'P3'),
    ('S3', 'HIGH', 'P2'), ('S3', 'MEDIUM', 'P3'), ('S3', 'LOW', 'P4'),
    ('S4', 'HIGH', 'P3'), ('S4', 'MEDIUM', 'P4'), ('S4', 'LOW', 'P4');

-- Parâmetros de detecção de surto (RN05). Linha única.
CREATE TABLE outbreak_config (
    id             SMALLINT     PRIMARY KEY CHECK (id = 1),
    min_tickets    INTEGER      NOT NULL CHECK (min_tickets >= 2),
    window_minutes INTEGER      NOT NULL CHECK (window_minutes > 0),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_by     VARCHAR(255)
);

INSERT INTO outbreak_config (id, min_tickets, window_minutes) VALUES (1, 3, 15);

-- Nível de urgência declarado na triagem (o campo "urgency" continua sendo o texto livre).
ALTER TABLE ticket ADD COLUMN urgency_level VARCHAR(10)
    CHECK (urgency_level IN ('HIGH', 'MEDIUM', 'LOW'));

-- Índice para o job de SLA, que agora lê só chamados ativos ou resolvidos.
CREATE INDEX idx_ticket_kind_status ON ticket (kind, status);

-- Redefinição de senha: guarda apenas o hash SHA-256 do token.
CREATE TABLE password_reset_token (
    id         BIGSERIAL    PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id),
    token_hash VARCHAR(64)  NOT NULL UNIQUE,
    expires_at TIMESTAMPTZ  NOT NULL,
    used_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_password_reset_user ON password_reset_token (user_id);
