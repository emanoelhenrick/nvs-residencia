-- ============================================================================
-- V7 - Dados de demonstração alinhados ao frontend
--   Senha de todos os usuários demo: demo@nexo123
-- ============================================================================

-- 1. CATEGORIAS (nomes usados pelo frontend) ---------------------------------
UPDATE category SET name = 'Pagamentos'
WHERE name = 'Pagamento' AND NOT EXISTS (SELECT 1 FROM category WHERE name = 'Pagamentos');
UPDATE category SET name = 'Impressora'
WHERE name = 'Impressora/Leitor' AND NOT EXISTS (SELECT 1 FROM category WHERE name = 'Impressora');
UPDATE category SET name = 'Rede'
WHERE name = 'Rede/Internet' AND NOT EXISTS (SELECT 1 FROM category WHERE name = 'Rede');

INSERT INTO category (name)
SELECT v.name
FROM (VALUES ('PDV'), ('Pagamentos'), ('Impressora'), ('Serviços'), ('Rede')) AS v(name)
WHERE NOT EXISTS (SELECT 1 FROM category c WHERE c.name = v.name);

-- 2. LIMPEZA DO SEED LEGADO (somente o que não está em uso) -------------------
DELETE FROM users u
WHERE u.email IN ('joao@nexo.com', 'rui@nexo.com', 'carlos@nexo.com', 'paula@nexo.com',
                  'pedro@nexo.com', 'ana@nexo.com', 'maria@nexo.com')
  AND NOT EXISTS (SELECT 1 FROM ticket t
                  WHERE t.requester_id = u.id OR t.assignee_id = u.id
                     OR t.supplier_user_id = u.id)
  AND NOT EXISTS (SELECT 1 FROM ticket_comment c WHERE c.author_user_id = u.id);

DELETE FROM device d
WHERE d.unit_id IN ('LJ-001', 'LJ-002', 'LJ-003', 'CD-001')
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.device_id = d.id);

DELETE FROM unit n
WHERE n.id IN ('LJ-001', 'LJ-002', 'LJ-003', 'CD-001')
  AND NOT EXISTS (SELECT 1 FROM users u WHERE u.unit_id = n.id)
  AND NOT EXISTS (SELECT 1 FROM ticket t WHERE t.unit_id = n.id)
  AND NOT EXISTS (SELECT 1 FROM device d WHERE d.unit_id = n.id);

-- 3. UNIDADES -----------------------------------------------------------------
INSERT INTO unit (id, type, city, uf, manager) VALUES
    ('Loja 042', 'STORE',               'Recife',   'PE', 'Ana Silva'),
    ('Loja 015', 'STORE',               'Salvador', 'BA', 'Bruno Rocha'),
    ('Loja 028', 'STORE',               'Natal',    'RN', 'Lúcia Moura'),
    ('Loja 009', 'STORE',               'Maceió',   'AL', 'Rita Gomes'),
    ('CD 003',   'DISTRIBUTION_CENTER', 'Jaboatão', 'PE', 'Pedro Alves'),
    ('CD 001',   'DISTRIBUTION_CENTER', 'Recife',   'PE', 'Sérgio Lima')
ON CONFLICT (id) DO NOTHING;

-- 4. USUÁRIOS DEMO ------------------------------------------------------------
INSERT INTO users (code, name, email, password, role, unit_id, team_id, supplier, device, active)
SELECT v.code, v.name, v.email, '$2a$10$5.toA60ovuPwkakB1Yv0t.Z/nqmOqpXFrcdzAw/tKjkKhl0Hp1pIa', v.role, v.unit_id,
       (SELECT t.id FROM team t WHERE t.name = v.team_name), v.supplier, v.device, v.active
FROM (VALUES
    ('USR-02518', 'Ana Silva',     'ana.silva@nexovarejo.com.br',     'REQUESTER',    'Loja 042', NULL,             NULL,      'PDV-07', TRUE),
    ('USR-03001', 'Bruno Rocha',   'bruno.rocha@nexovarejo.com.br',   'REQUESTER',    'Loja 015', NULL,             NULL,      'PDV-03', TRUE),
    ('USR-03002', 'Fernanda Dias', 'fernanda.dias@nexovarejo.com.br', 'REQUESTER',    'Loja 009', NULL,             NULL,      NULL,     FALSE),
    ('USR-00841', 'Marina Costa',  'marina.costa@nexovarejo.com.br',  'TRIAGE_AGENT', NULL,       'Suporte N1',     NULL,      NULL,     TRUE),
    ('USR-00877', 'Rafael Melo',   'rafael.melo@nexovarejo.com.br',   'SPECIALIST',   NULL,       'Sistemas N2',    NULL,      NULL,     TRUE),
    ('USR-00915', 'João Santos',   'joao.santos@nexovarejo.com.br',   'SPECIALIST',   NULL,       'Infraestrutura', NULL,      NULL,     TRUE),
    ('EXT-00072', 'Carlos Nunes',  'carlos@tecprint.com.br',          'SUPPLIER',     NULL,       NULL,             'TecPrint', NULL,    TRUE),
    ('USR-00102', 'Paulo Lima',    'paulo.lima@nexovarejo.com.br',    'LEADER',       NULL,       NULL,             NULL,      NULL,     TRUE)
) AS v(code, name, email, role, unit_id, team_name, supplier, device, active)
WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.email = v.email);

-- 5. CHAMADOS DE EXEMPLO (datas relativas ao momento da migração) ----------------
DO $seed$
DECLARE
    u_ana     BIGINT; u_bruno BIGINT; u_marina BIGINT; u_rafael BIGINT; u_carlos BIGINT;
    c_pdv     BIGINT; c_pag   BIGINT; c_imp    BIGINT;
    t_id      BIGINT;
    yr        TEXT := to_char(now(), 'YYYY');
    ANA       TEXT := 'Ana Silva · USR-02518';
    BRUNO     TEXT := 'Bruno Rocha · USR-03001';
    MARINA    TEXT := 'Marina Costa · N1';
    RAFAEL    TEXT := 'Rafael Melo · Especialista';
BEGIN
    IF EXISTS (SELECT 1 FROM ticket WHERE title = 'Venda não finaliza no terminal') THEN
        RETURN;
    END IF;

    SELECT id INTO u_ana    FROM users WHERE email = 'ana.silva@nexovarejo.com.br';
    SELECT id INTO u_bruno  FROM users WHERE email = 'bruno.rocha@nexovarejo.com.br';
    SELECT id INTO u_marina FROM users WHERE email = 'marina.costa@nexovarejo.com.br';
    SELECT id INTO u_rafael FROM users WHERE email = 'rafael.melo@nexovarejo.com.br';
    SELECT id INTO u_carlos FROM users WHERE email = 'carlos@tecprint.com.br';
    SELECT id INTO c_pdv FROM category WHERE name = 'PDV';
    SELECT id INTO c_pag FROM category WHERE name = 'Pagamentos';
    SELECT id INTO c_imp FROM category WHERE name = 'Impressora';

    -- (1) Em atendimento, P2, com comentários e evidências ---------------------
    INSERT INTO ticket (protocol, kind, title, description, category_id, requester_id, unit_id,
                        status, priority, severity, error_code, impact, urgency, device_label,
                        assignee_id, opened_at, first_response_at, first_response_by, first_response_text)
    VALUES ('NX-' || yr || '-' || lpad(nextval('ticket_protocol_seq')::text, 6, '0'), 'CHAMADO',
            'Venda não finaliza no terminal',
            'O PDV-07 retorna o erro E204 ao finalizar a venda. O pagamento não foi confirmado e a venda permanece aberta. Os demais terminais continuam operando; os clientes foram direcionados aos outros caixas.',
            c_pdv, u_ana, 'Loja 042', 'IN_PROGRESS', 'P2', 'S2', 'E204',
            'Um terminal sem finalizar vendas.', 'Venda pendente e fila no caixa; sem alternativa neste terminal.',
            'PDV-07', u_marina, now() - interval '245 minutes', now() - interval '231 minutes',
            'Marina Costa', 'Chamado classificado e atribuído a Marina Costa.')
    RETURNING id INTO t_id;
    INSERT INTO ticket_evidence (ticket_id, name, size_kb, by_name, note, kind, created_at) VALUES
        (t_id, 'terminal-pdv07.jpg', 310, 'Ana Silva', 'foto inicial da operação', 'INICIAL', now() - interval '245 minutes'),
        (t_id, 'erro-pdv.jpg',       482, 'Ana Silva', 'recebida de Ana Silva',    'COMPLEMENTAR', now() - interval '200 minutes');
    INSERT INTO ticket_comment (ticket_id, author, author_user_id, text, created_at) VALUES
        (t_id, 'Marina Costa', u_marina, 'Ana, envie uma foto da mensagem de erro para continuarmos o diagnóstico.', now() - interval '223 minutes'),
        (t_id, 'Ana Silva',    u_ana,    'Foto enviada. O erro E204 permanece no terminal PDV-07.',                  now() - interval '200 minutes');
    INSERT INTO ticket_history (ticket_id, author, from_label, to_label, text, kind, created_at) VALUES
        (t_id, ANA,    NULL,           'Aberto',         'Venda não finaliza no terminal. Contexto Loja 042 · Recife · PDV-07 capturado.', 'OPEN',   now() - interval '245 minutes'),
        (t_id, MARINA, 'Aberto',       'Em triagem',     'Classificação inicial: S2; P2.',                                               'TRIAGE', now() - interval '232 minutes'),
        (t_id, MARINA, 'Em triagem',   'Em atendimento', 'Responsável anterior: Fila N1; novo: Marina Costa. Primeira resposta registrada.', 'ASSIGN', now() - interval '231 minutes');

    -- (2) P1 em atenção (≈81% do TMS), atribuído a especialista ------------------
    INSERT INTO ticket (protocol, kind, title, description, category_id, requester_id, unit_id,
                        status, priority, severity, error_code, impact, urgency, device_label,
                        assignee_id, opened_at, first_response_at, first_response_by, first_response_text)
    VALUES ('NX-' || yr || '-' || lpad(nextval('ticket_protocol_seq')::text, 6, '0'), 'CHAMADO',
            'Pagamento TEF sem retorno',
            'Pagamento TEF sem retorno na Loja 015 · Salvador. Rafael Melo acompanha o atendimento do terminal PDV-03.',
            c_pag, u_bruno, 'Loja 015', 'IN_PROGRESS', 'P1', 'S1', 'TEF-504',
            'Vendas com cartão sem confirmação no PDV-03.', 'Operação de caixa parada para cartão.',
            'PDV-03', u_rafael, now() - interval '97 minutes', now() - interval '87 minutes',
            'Rafael Melo', 'Em análise do retorno do TEF.')
    RETURNING id INTO t_id;
    INSERT INTO ticket_evidence (ticket_id, name, size_kb, by_name, note, kind, created_at)
    VALUES (t_id, 'log-tef.txt', 4, 'Bruno Rocha', 'relato de falha no TEF', 'RELATO', now() - interval '97 minutes');
    INSERT INTO ticket_history (ticket_id, author, from_label, to_label, text, kind, created_at) VALUES
        (t_id, BRUNO,  NULL,         'Aberto',         'Pagamento TEF sem retorno. Contexto Loja 015 · Salvador · PDV-03 capturado.', 'OPEN',   now() - interval '97 minutes'),
        (t_id, RAFAEL, 'Em triagem', 'Em atendimento', 'Assumiu o atendimento. Primeira resposta registrada.',                        'ASSIGN', now() - interval '87 minutes');

    -- (3) Em triagem, sem classificação ----------------------------------------
    INSERT INTO ticket (protocol, kind, title, description, category_id, requester_id, unit_id,
                        status, error_code, impact, device_label, opened_at)
    VALUES ('NX-' || yr || '-' || lpad(nextval('ticket_protocol_seq')::text, 6, '0'), 'CHAMADO',
            'Terminal trava ao concluir venda',
            'O PDV-08 trava ao concluir a venda e retorna o erro E204.',
            c_pdv, u_ana, 'Loja 042', 'IN_TRIAGE', 'E204',
            'Um terminal não conclui vendas; fila direcionada aos outros caixas.', 'PDV-08',
            now() - interval '240 minutes')
    RETURNING id INTO t_id;
    INSERT INTO ticket_evidence (ticket_id, name, size_kb, by_name, note, kind, created_at)
    VALUES (t_id, 'captura-pdv08.jpg', 390, 'Ana Silva', 'captura inicial', 'INICIAL', now() - interval '240 minutes');
    INSERT INTO ticket_history (ticket_id, author, from_label, to_label, text, kind, created_at) VALUES
        (t_id, ANA,    NULL,     'Aberto',     'Terminal trava ao concluir venda. Contexto Loja 042 · Recife · PDV-08 capturado.', 'OPEN',   now() - interval '240 minutes'),
        (t_id, MARINA, 'Aberto', 'Em triagem', 'Triagem iniciada.',                                                              'TRIAGE', now() - interval '235 minutes');

    -- (4) e (5) Abertos, mesma categoria/unidade em janela curta (sugestão de incidente)
    INSERT INTO ticket (protocol, kind, title, description, category_id, requester_id, unit_id,
                        status, error_code, impact, device_label, opened_at)
    VALUES ('NX-' || yr || '-' || lpad(nextval('ticket_protocol_seq')::text, 6, '0'), 'CHAMADO',
            'Falha na confirmação da venda',
            'Falha na confirmação da venda no PDV-09 (E204).',
            c_pdv, u_ana, 'Loja 042', 'OPEN', 'E204',
            'Vendas não confirmadas no terminal.', 'PDV-09', now() - interval '233 minutes')
    RETURNING id INTO t_id;
    INSERT INTO ticket_evidence (ticket_id, name, size_kb, by_name, note, kind, created_at)
    VALUES (t_id, 'pdv09.jpg', 280, 'Ana Silva', 'foto inicial da operação', 'INICIAL', now() - interval '233 minutes');
    INSERT INTO ticket_history (ticket_id, author, from_label, to_label, text, kind, created_at)
    VALUES (t_id, ANA, NULL, 'Aberto', 'Falha na confirmação da venda. Contexto Loja 042 · Recife · PDV-09 capturado.', 'OPEN', now() - interval '233 minutes');

    INSERT INTO ticket (protocol, kind, title, description, category_id, requester_id, unit_id,
                        status, error_code, impact, device_label, opened_at)
    VALUES ('NX-' || yr || '-' || lpad(nextval('ticket_protocol_seq')::text, 6, '0'), 'CHAMADO',
            'PDV não registra pagamento',
            'O PDV-10 não registra o pagamento e exibe o erro E204.',
            c_pdv, u_ana, 'Loja 042', 'OPEN', 'E204',
            'Terminal sem registrar pagamentos.', 'PDV-10', now() - interval '230 minutes')
    RETURNING id INTO t_id;
    INSERT INTO ticket_evidence (ticket_id, name, size_kb, by_name, note, kind, created_at)
    VALUES (t_id, 'pdv10.jpg', 301, 'Ana Silva', 'foto inicial da operação', 'INICIAL', now() - interval '230 minutes');
    INSERT INTO ticket_history (ticket_id, author, from_label, to_label, text, kind, created_at)
    VALUES (t_id, ANA, NULL, 'Aberto', 'PDV não registra pagamento. Contexto Loja 042 · Recife · PDV-10 capturado.', 'OPEN', now() - interval '230 minutes');

    -- (6) Aguardando fornecedor (SLA pausado) -------------------------------------
    INSERT INTO ticket (protocol, kind, title, description, category_id, requester_id, unit_id,
                        status, priority, severity, error_code, impact, urgency, device_label,
                        assignee_id, supplier_user_id, opened_at, first_response_at, first_response_by,
                        first_response_text, sla_paused_at, tms_clock_paused, tms_pause_eligible,
                        pause_reason)
    VALUES ('NX-' || yr || '-' || lpad(nextval('ticket_protocol_seq')::text, 6, '0'), 'CHAMADO',
            'Impressora de cupom não imprime',
            'A impressora fiscal do PDV-03 não imprime o cupom após a troca de bobina.',
            c_imp, u_bruno, 'Loja 015', 'WAITING_THIRD_PARTY', 'P3', 'S3', 'IMP-02',
            'Cupons não impressos em um caixa.', 'Cliente precisa de comprovante; há outro caixa disponível.',
            'PDV-03', u_rafael, u_carlos, now() - interval '300 minutes', now() - interval '280 minutes',
            'Rafael Melo', 'Chamado classificado e atribuído a Rafael Melo.', now() - interval '60 minutes',
            TRUE, TRUE, 'Aguardando laudo técnico da TecPrint sobre a cabeça de impressão.')
    RETURNING id INTO t_id;
    INSERT INTO ticket_evidence (ticket_id, name, size_kb, by_name, note, kind, created_at)
    VALUES (t_id, 'impressora.jpg', 220, 'Bruno Rocha', 'foto inicial da operação', 'INICIAL', now() - interval '300 minutes');
    INSERT INTO ticket_history (ticket_id, author, from_label, to_label, text, kind, created_at) VALUES
        (t_id, BRUNO,  NULL,             'Aberto',                          'Impressora de cupom não imprime. Contexto Loja 015 · Salvador · PDV-03 capturado.', 'OPEN',   now() - interval '300 minutes'),
        (t_id, RAFAEL, 'Em triagem',     'Em atendimento',                  'Responsável anterior: Fila N1; novo: Rafael Melo. Primeira resposta registrada.',      'ASSIGN', now() - interval '280 minutes'),
        (t_id, RAFAEL, 'Em atendimento', 'Aguardando Terceiro/Fornecedor',  'Aguardando laudo técnico da TecPrint sobre a cabeça de impressão. TMS congelado.',     'PAUSE',  now() - interval '60 minutes');
END
$seed$;
