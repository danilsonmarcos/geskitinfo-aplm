MERGE INTO departments (id, name) KEY (id) VALUES
    ('DTI', 'Departamento de Tecnologias de Informação'),
    ('DET', 'Departamento de Engenharias e Tecnologias'),
    ('DGC', 'Departamento de Geociências'),
    ('DCSA', 'Departamento de Ciências Sociais Aplicadas');

-- So insere se faltar, para nao desfazer alteracoes feitas na configuracao
INSERT INTO profile_config (profile, can_borrow_for_self, loan_hours)
SELECT 'SOLICITANTE', TRUE, 48 WHERE NOT EXISTS (SELECT 1 FROM profile_config WHERE profile = 'SOLICITANTE');
INSERT INTO profile_config (profile, can_borrow_for_self, loan_hours)
SELECT 'TECNICO', TRUE, 48 WHERE NOT EXISTS (SELECT 1 FROM profile_config WHERE profile = 'TECNICO');
