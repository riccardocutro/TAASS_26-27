CREATE TABLE posti (
                       id      UUID PRIMARY KEY,
                       sala_id UUID        NOT NULL REFERENCES sale (id) ON DELETE RESTRICT,
                       fila    VARCHAR(10) NOT NULL,
                       numero  INT         NOT NULL CHECK (numero > 0),
                       CONSTRAINT uq_posti_sala_fila_numero UNIQUE (sala_id, fila, numero)
);

CREATE TABLE blocchi_posti (
                               id              UUID PRIMARY KEY,
                               spettacolo_id   UUID         NOT NULL REFERENCES spettacoli (id) ON DELETE RESTRICT,
                               user_id         UUID         NOT NULL,
                               idempotency_key VARCHAR(128) NOT NULL,
                               stato           VARCHAR(20)  NOT NULL CHECK (stato IN ('ATTIVO', 'CONFERMATO', 'RILASCIATO', 'SCADUTO')),
                               creato_il       TIMESTAMPTZ  NOT NULL,
                               scade_il        TIMESTAMPTZ  NOT NULL,
                               CONSTRAINT chk_blocchi_scadenza CHECK (scade_il > creato_il),
                               CONSTRAINT uq_blocchi_spettacolo_idempotency UNIQUE (spettacolo_id, idempotency_key)
);

CREATE INDEX idx_blocchi_attivi_scadenza
    ON blocchi_posti (spettacolo_id, scade_il)
    WHERE stato = 'ATTIVO';

CREATE TABLE blocchi_posti_dettagli (
                                        blocco_id     UUID    NOT NULL REFERENCES blocchi_posti (id) ON DELETE CASCADE,
                                        spettacolo_id UUID    NOT NULL REFERENCES spettacoli (id) ON DELETE RESTRICT,
                                        posto_id      UUID    NOT NULL REFERENCES posti (id) ON DELETE RESTRICT,
                                        attivo        BOOLEAN NOT NULL DEFAULT TRUE,
                                        PRIMARY KEY (blocco_id, posto_id)
);

CREATE UNIQUE INDEX uq_spettacolo_posto_occupato
    ON blocchi_posti_dettagli (spettacolo_id, posto_id)
    WHERE attivo = TRUE;
