CREATE TABLE IF NOT EXISTS departments (
    id   VARCHAR(10) PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

-- Configuracao central do emprestimo por perfil (nota 3 do enunciado)
CREATE TABLE IF NOT EXISTS profile_config (
    profile             VARCHAR(20) PRIMARY KEY,
    can_borrow_for_self BOOLEAN NOT NULL,
    loan_hours          INT NOT NULL
);

CREATE TABLE IF NOT EXISTS users (
    email         VARCHAR(80) PRIMARY KEY,
    name          VARCHAR(100) NOT NULL,
    password_hash VARCHAR(64),
    password_salt VARCHAR(32),
    department_id VARCHAR(10) NOT NULL REFERENCES departments (id),
    profile       VARCHAR(20) NOT NULL REFERENCES profile_config (profile),
    failed_logins INT DEFAULT 0 NOT NULL,
    locked_until  TIMESTAMP WITH TIME ZONE
);

-- Guarda-se o SHA-256 do ID de sessao, nunca o ID em claro
CREATE TABLE IF NOT EXISTS sessions (
    id_hash       VARCHAR(64) PRIMARY KEY,
    email         VARCHAR(80) NOT NULL REFERENCES users (email),
    last_activity TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE IF NOT EXISTS equipments (
    code          VARCHAR(20) PRIMARY KEY,
    type          VARCHAR(40) NOT NULL,
    brand         VARCHAR(40) NOT NULL,
    model         VARCHAR(60) NOT NULL,
    serial_number VARCHAR(60) NOT NULL,
    accessories   VARCHAR(200),
    status        VARCHAR(20) NOT NULL -- DISPONIVEL | RESERVADO | EMPRESTADO | AVARIADO
);

CREATE TABLE IF NOT EXISTS orders (
    code             VARCHAR(20) PRIMARY KEY,
    technician_email VARCHAR(80) NOT NULL REFERENCES users (email),
    requester_email  VARCHAR(80) REFERENCES users (email), -- vazio ate ao levantamento
    status           VARCHAR(20) NOT NULL, -- REGISTADO | PENDENTE | CANCELADO | DEVOLVIDO | REPASSADO | ARQUIVADO
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    picked_up_at     TIMESTAMP WITH TIME ZONE,
    due_at           TIMESTAMP WITH TIME ZONE,
    return_place     VARCHAR(100),
    handed_over_at   TIMESTAMP WITH TIME ZONE,
    handed_over_to   VARCHAR(80) REFERENCES users (email),
    returned_at      TIMESTAMP WITH TIME ZONE,
    returned_to      VARCHAR(80) REFERENCES users (email)
);

-- Colunas da Parte 2, acrescentadas assim para servirem tambem as bases de dados ja criadas
ALTER TABLE orders ADD COLUMN IF NOT EXISTS version INT DEFAULT 1 NOT NULL; -- sobe quando a lista muda
ALTER TABLE orders ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP WITH TIME ZONE; -- limite para levantar

CREATE TABLE IF NOT EXISTS order_items (
    order_code     VARCHAR(20) NOT NULL REFERENCES orders (code),
    equipment_code VARCHAR(20) NOT NULL REFERENCES equipments (code),
    PRIMARY KEY (order_code, equipment_code)
);

-- Rastreio: um registo por acontecimento do pedido
CREATE TABLE IF NOT EXISTS order_events (
    order_code   VARCHAR(20) NOT NULL REFERENCES orders (code),
    seq          INT NOT NULL,
    type         VARCHAR(20) NOT NULL, -- CRIADO | ALTERADO | CANCELADO | EXPIRADO | LEVANTADO | REPASSADO | DEVOLVIDO ...
    author_email VARCHAR(80) NOT NULL REFERENCES users (email),
    happened_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    PRIMARY KEY (order_code, seq)
);

CREATE TABLE IF NOT EXISTS problem_reports (
    id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    order_code     VARCHAR(20) NOT NULL REFERENCES orders (code),
    equipment_code VARCHAR(20) NOT NULL REFERENCES equipments (code),
    type           VARCHAR(30) NOT NULL, -- NAO_LIGA | DANO_FISICO | ACESSORIO_EM_FALTA | EQUIPAMENTO_EM_FALTA | OUTRO
    description    VARCHAR(500) NOT NULL,
    author_email   VARCHAR(80) NOT NULL REFERENCES users (email),
    happened_at    TIMESTAMP WITH TIME ZONE NOT NULL
);
