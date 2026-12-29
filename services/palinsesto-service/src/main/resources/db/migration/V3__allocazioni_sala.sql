CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE allocazioni_sala (
                                  id                  UUID PRIMARY KEY,
                                  evento_id           UUID        NOT NULL,
                                  sala_id             UUID        NOT NULL REFERENCES sale (id) ON DELETE RESTRICT,
                                  idempotency_key     UUID        NOT NULL,
                                  inizio              TIMESTAMPTZ NOT NULL,
                                  fine                TIMESTAMPTZ NOT NULL,
                                  numero_partecipanti INT         NOT NULL CHECK (numero_partecipanti > 0),
                                  stato               VARCHAR(20) NOT NULL CHECK (stato IN ('OPZIONATA', 'CONFERMATA', 'RILASCIATA', 'SCADUTA')),
                                  creata_il           TIMESTAMPTZ NOT NULL,
                                  scade_il            TIMESTAMPTZ NOT NULL,
                                  CONSTRAINT chk_allocazioni_intervallo CHECK (fine > inizio),
                                  CONSTRAINT chk_allocazioni_scadenza CHECK (scade_il > creata_il),
                                  CONSTRAINT uq_allocazioni_idempotency UNIQUE (idempotency_key),
                                  CONSTRAINT ex_allocazioni_sala_intervallo
                                      EXCLUDE USING gist (
                                      sala_id WITH =,
                                      tstzrange(inizio, fine, '[)') WITH &&
                                      )
                                      WHERE (stato IN ('OPZIONATA', 'CONFERMATA'))
);

CREATE INDEX idx_allocazioni_opzionate_scadenza
    ON allocazioni_sala (sala_id, scade_il)
    WHERE stato = 'OPZIONATA';
