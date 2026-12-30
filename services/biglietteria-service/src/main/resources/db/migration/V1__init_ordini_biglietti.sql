CREATE TABLE ordini_biglietti (
                                  id                  UUID         PRIMARY KEY,
                                  user_id             UUID         NOT NULL,
                                  spettacolo_id       UUID         NOT NULL,
                                  blocco_id           UUID,
                                  idempotency_key     VARCHAR(128) NOT NULL,
                                  stato               VARCHAR(25)  NOT NULL CHECK (stato IN ('IN_ATTESA_PAGAMENTO', 'PAGATO', 'CONFERMATO', 'ANNULLATO', 'SCADUTO')),
                                  totale_centesimi    INTEGER      NOT NULL CHECK (totale_centesimi >= 0),
                                  creato_il           TIMESTAMPTZ  NOT NULL,
                                  aggiornato_il       TIMESTAMPTZ  NOT NULL,
                                  scade_il            TIMESTAMPTZ,
                                  version             BIGINT       NOT NULL DEFAULT 0,
                                  CONSTRAINT chk_ordini_scadenza CHECK (scade_il IS NULL OR scade_il > creato_il),
                                  CONSTRAINT uq_ordini_idempotency UNIQUE (idempotency_key)
);

CREATE INDEX idx_ordini_attesa_scadenza
    ON ordini_biglietti (scade_il)
    WHERE stato = 'IN_ATTESA_PAGAMENTO';

CREATE TABLE biglietti (
                           id               UUID        PRIMARY KEY,
                           ordine_id        UUID        NOT NULL REFERENCES ordini_biglietti (id) ON DELETE CASCADE,
                           spettacolo_id    UUID        NOT NULL,
                           posto_id         UUID        NOT NULL,
                           codice_posto     VARCHAR(16) NOT NULL,
                           prezzo_centesimi INTEGER     NOT NULL CHECK (prezzo_centesimi >= 0)
);

CREATE INDEX idx_biglietti_ordine_id
    ON biglietti (ordine_id);