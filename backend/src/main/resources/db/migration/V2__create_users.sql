-- DES-DB-001
CREATE TABLE users (
    id            uuid         PRIMARY KEY,
    login_id      varchar(30)  NOT NULL UNIQUE,
    password_hash varchar(100) NOT NULL,
    display_name  varchar(50)  NOT NULL,
    created_at    timestamptz  NOT NULL DEFAULT now()
);
