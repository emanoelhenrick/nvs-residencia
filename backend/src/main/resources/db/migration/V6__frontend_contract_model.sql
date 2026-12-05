-- ============================================================================
-- V6 - Modelo de dados do contrato com o frontend
--   * location  -> unit   (id textual, cidade, UF e gerente)
--   * users     -> codigo publico, ativo/inativo, fornecedor e dispositivo
--   * ticket    -> titulo, impacto, severidade, responsavel, incidente pai...
--   * ticket_event (JSONB) -> historico, comentarios, evidencias e acoes tipados
--   * notification e access_log
-- ============================================================================

-- 1. UNIDADES ----------------------------------------------------------------
CREATE TABLE unit (
    id      VARCHAR(30)  PRIMARY KEY,
    type    VARCHAR(30)  NOT NULL CHECK (type IN ('STORE', 'DISTRIBUTION_CENTER')),
    city    VARCHAR(100) NOT NULL,
    uf      VARCHAR(2)   NOT NULL,
    manager VARCHAR(255) NOT NULL
);

-- Preserva as localizações já cadastradas (o codigo vira o id da unidade).
INSERT INTO unit (id, type, city, uf, manager)
SELECT code, type, LEFT(name, 100), 'PE', 'Não informado'
FROM location;

ALTER TABLE users  ADD COLUMN unit_id VARCHAR(30) REFERENCES unit (id);
ALTER TABLE device ADD COLUMN unit_id VARCHAR(30) REFERENCES unit (id);
ALTER TABLE ticket ADD COLUMN unit_id VARCHAR(30) REFERENCES unit (id);

UPDATE users  u SET unit_id = l.code FROM location l WHERE u.location_id = l.id;
UPDATE device d SET unit_id = l.code FROM location l WHERE d.location_id = l.id;
UPDATE ticket t SET unit_id = l.code FROM location l WHERE t.location_id = l.id;

ALTER TABLE device ALTER COLUMN unit_id SET NOT NULL;
ALTER TABLE ticket ALTER COLUMN unit_id SET NOT NULL;

ALTER TABLE users  DROP COLUMN location_id;
ALTER TABLE device DROP COLUMN location_id;
ALTER TABLE ticket DROP COLUMN location_id;   -- derruba idx_ticket_category_location_opened

DROP TABLE location;

CREATE INDEX idx_ticket_category_unit_opened ON ticket (category_id, unit_id, opened_at);
CREATE INDEX idx_ticket_unit_opened          ON ticket (unit_id, opened_at);

-- 2. USUARIOS ----------------------------------------------------------------
-- Codigo publico (ex.: USR-10000 / EXT-10001) exposto ao frontend como "id".
CREATE SEQUENCE user_code_seq START WITH 10000 INCREMENT BY 1;

ALTER TABLE users
    ADD COLUMN code     VARCHAR(20),
    ADD COLUMN active   BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN supplier VARCHAR(120),
    ADD COLUMN device   VARCHAR(60);

UPDATE users
SET code = CASE WHEN role = 'SUPPLIER' THEN 'EXT-' ELSE 'USR-' END
           || LPAD(nextval('user_code_seq')::text, 5, '0');

ALTER TABLE users ALTER COLUMN code SET NOT NULL;
ALTER TABLE users ADD CONSTRAINT uq_users_code UNIQUE (code);

-- 3. CHAMADOS ----------------------------------------------------------------
ALTER TABLE ticket
    ADD COLUMN kind                VARCHAR(20) NOT NULL DEFAULT 'CHAMADO'
        CHECK (kind IN ('CHAMADO', 'INCIDENTE_PAI')),
    ADD COLUMN title               VARCHAR(255),
    ADD COLUMN error_code          VARCHAR(100) NOT NULL DEFAULT '—',
    ADD COLUMN impact              TEXT NOT NULL DEFAULT '',
    ADD COLUMN affects_others      BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN scope               VARCHAR(10) NOT NULL DEFAULT 'THIS'
        CHECK (scope IN ('THIS', 'OTHERS')),
    ADD COLUMN severity            VARCHAR(2)
        CHECK (severity IN ('S1', 'S2', 'S3', 'S4')),
    ADD COLUMN urgency             TEXT NOT NULL DEFAULT '',
    ADD COLUMN device_label        VARCHAR(100) NOT NULL DEFAULT '—',
    ADD COLUMN assignee_id         BIGINT REFERENCES users (id),
    ADD COLUMN supplier_user_id    BIGINT REFERENCES users (id),
    ADD COLUMN parent_id           BIGINT REFERENCES ticket (id),
    ADD COLUMN pause_reason        TEXT,
    ADD COLUMN first_response_by   VARCHAR(255),
    ADD COLUMN first_response_text TEXT,
    ADD COLUMN closed_auto_at      TIMESTAMPTZ;

UPDATE ticket SET title = LEFT(description, 60);
ALTER TABLE ticket ALTER COLUMN title SET NOT NULL;

-- O incidente pai nao tem solicitante (nasce de um agrupamento de chamados).
ALTER TABLE ticket ALTER COLUMN requester_id DROP NOT NULL;

CREATE INDEX idx_ticket_parent ON ticket (parent_id);

-- 4. HISTORICO, COMENTARIOS, EVIDENCIAS E ACOES -------------------------------
CREATE TABLE ticket_history (
    id         BIGSERIAL    PRIMARY KEY,
    ticket_id  BIGINT       NOT NULL REFERENCES ticket (id),
    author     VARCHAR(255) NOT NULL,
    from_label VARCHAR(255),
    to_label   VARCHAR(255) NOT NULL,
    text       TEXT         NOT NULL,
    kind       VARCHAR(20)  NOT NULL
        CHECK (kind IN ('OPEN', 'TRIAGE', 'ASSIGN', 'PAUSE', 'RESUME', 'RESOLVE',
                        'CANCEL', 'REOPEN', 'CLOSE', 'SLA', 'ESCALATION', 'LINK',
                        'REASSESSMENT', 'CONTINUE')),
    created_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_ticket_history_ticket ON ticket_history (ticket_id, created_at);

CREATE TABLE ticket_comment (
    id             BIGSERIAL    PRIMARY KEY,
    ticket_id      BIGINT       NOT NULL REFERENCES ticket (id),
    author         VARCHAR(255) NOT NULL,
    author_user_id BIGINT       REFERENCES users (id),
    text           TEXT         NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_ticket_comment_ticket ON ticket_comment (ticket_id, created_at);

CREATE TABLE ticket_evidence (
    id         BIGSERIAL    PRIMARY KEY,
    ticket_id  BIGINT       NOT NULL REFERENCES ticket (id),
    name       VARCHAR(255) NOT NULL,
    size_kb    INTEGER      NOT NULL,
    by_name    VARCHAR(255) NOT NULL,
    note       VARCHAR(500) NOT NULL,
    kind       VARCHAR(20)  NOT NULL
        CHECK (kind IN ('INICIAL', 'COMPLEMENTAR', 'LAUDO', 'RELATO')),
    created_at TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_ticket_evidence_ticket ON ticket_evidence (ticket_id, created_at);

-- Registros auditaveis (resolucao, cancelamento, reabertura, reavaliacao,
-- escalonamento, decisao de agrupamento e descarte de sugestao).
CREATE TABLE ticket_action (
    id            BIGSERIAL    PRIMARY KEY,
    ticket_id     BIGINT       NOT NULL REFERENCES ticket (id),
    kind          VARCHAR(30)  NOT NULL
        CHECK (kind IN ('RESOLUTION', 'CANCELLATION', 'REOPENING', 'REASSESSMENT',
                        'ESCALATION', 'GROUP', 'GROUP_DISMISSED')),
    text          TEXT         NOT NULL,
    author        VARCHAR(255) NOT NULL,
    criterion     TEXT,
    evidence_note TEXT,
    created_at    TIMESTAMPTZ  NOT NULL
);
CREATE INDEX idx_ticket_action_ticket ON ticket_action (ticket_id, created_at);

-- Migracao (melhor esforco) do log antigo ticket_event para as novas tabelas.
INSERT INTO ticket_comment (ticket_id, author, author_user_id, text, created_at)
SELECT e.ticket_id,
       COALESCE(u.name, 'Sistema'),
       e.actor_id,
       COALESCE(e.payload ->> 'message', ''),
       e.created_at
FROM ticket_event e
LEFT JOIN users u ON u.id = e.actor_id
WHERE e.type = 'COMMENTED';

INSERT INTO ticket_history (ticket_id, author, from_label, to_label, text, kind, created_at)
SELECT e.ticket_id,
       COALESCE(u.name, 'Sistema'),
       NULL,
       CASE e.type
           WHEN 'CREATED'        THEN 'Aberto'
           WHEN 'CLASSIFIED'     THEN 'Classificado'
           WHEN 'ASSIGNED'       THEN 'Atribuído'
           WHEN 'SLA_ALERT'      THEN 'Alerta de SLA'
           ELSE CASE e.payload ->> 'status'
                    WHEN 'OPEN'                THEN 'Aberto'
                    WHEN 'IN_TRIAGE'           THEN 'Em triagem'
                    WHEN 'IN_PROGRESS'         THEN 'Em atendimento'
                    WHEN 'WAITING_REQUESTER'   THEN 'Aguardando Solicitante'
                    WHEN 'WAITING_THIRD_PARTY' THEN 'Aguardando Terceiro/Fornecedor'
                    WHEN 'RESOLVED'            THEN 'Resolvido'
                    WHEN 'CLOSED'              THEN 'Fechado'
                    WHEN 'CANCELLED'           THEN 'Cancelado'
                    WHEN 'REOPENED'            THEN 'Reaberto'
                    ELSE 'Status alterado'
                END
       END,
       CASE e.type
           WHEN 'CREATED'    THEN 'Chamado aberto.'
           WHEN 'CLASSIFIED' THEN 'Classificação registrada: prioridade '
                                  || COALESCE(e.payload ->> 'priority', '-') || '.'
           WHEN 'ASSIGNED'   THEN 'Atribuído à equipe '
                                  || COALESCE(e.payload ->> 'team', '-') || '.'
           WHEN 'SLA_ALERT'  THEN 'Alerta de SLA: 80% do '
                                  || COALESCE(e.payload ->> 'metric', 'prazo') || ' consumido.'
           ELSE 'Status alterado.'
       END,
       CASE e.type
           WHEN 'CREATED'    THEN 'OPEN'
           WHEN 'CLASSIFIED' THEN 'TRIAGE'
           WHEN 'ASSIGNED'   THEN 'ASSIGN'
           WHEN 'SLA_ALERT'  THEN 'SLA'
           ELSE CASE e.payload ->> 'status'
                    WHEN 'IN_TRIAGE'           THEN 'TRIAGE'
                    WHEN 'IN_PROGRESS'         THEN 'ASSIGN'
                    WHEN 'WAITING_REQUESTER'   THEN 'PAUSE'
                    WHEN 'WAITING_THIRD_PARTY' THEN 'PAUSE'
                    WHEN 'RESOLVED'            THEN 'RESOLVE'
                    WHEN 'CLOSED'              THEN 'CLOSE'
                    WHEN 'CANCELLED'           THEN 'CANCEL'
                    WHEN 'REOPENED'            THEN 'REOPEN'
                    ELSE 'OPEN'
                END
       END,
       e.created_at
FROM ticket_event e
LEFT JOIN users u ON u.id = e.actor_id
WHERE e.type <> 'COMMENTED';

DROP TABLE ticket_event;

-- 5. NOTIFICACOES E REGISTRO DE ACESSO -----------------------------------------
CREATE TABLE notification (
    id              BIGSERIAL    PRIMARY KEY,
    user_id         BIGINT       NOT NULL REFERENCES users (id),
    title           VARCHAR(255) NOT NULL,
    text            TEXT         NOT NULL,
    ticket_protocol VARCHAR(30),
    created_at      TIMESTAMPTZ  NOT NULL,
    is_read         BOOLEAN      NOT NULL DEFAULT FALSE
);
CREATE INDEX idx_notification_user_created ON notification (user_id, created_at DESC);

CREATE TABLE access_log (
    id         BIGSERIAL    PRIMARY KEY,
    created_at TIMESTAMPTZ  NOT NULL,
    by_name    VARCHAR(255) NOT NULL,
    title      VARCHAR(255) NOT NULL,
    text       TEXT         NOT NULL
);
CREATE INDEX idx_access_log_created ON access_log (created_at DESC);
