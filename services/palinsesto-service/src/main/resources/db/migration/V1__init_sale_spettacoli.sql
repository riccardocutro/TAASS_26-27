CREATE TABLE sale (
                      id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                      nome VARCHAR(100) NOT NULL UNIQUE,
                      capienza INTEGER NOT NULL CHECK (capienza > 0)
);

CREATE TABLE spettacoli (
                            id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                            sala_id UUID NOT NULL REFERENCES sale(id),
                            titolo VARCHAR(200) NOT NULL,
                            inizio TIMESTAMPTZ NOT NULL,
                            fine TIMESTAMPTZ NOT NULL,
                            stato VARCHAR(20) NOT NULL CHECK (stato IN ('PROGRAMMATO', 'CANCELLATO', 'CONCLUSO')),
                            prezzo_base_centesimi INTEGER NOT NULL CHECK (prezzo_base_centesimi >= 0),
                            CONSTRAINT chk_spettacoli_fascia_oraria CHECK (fine > inizio)
);

CREATE INDEX idx_spettacoli_sala_inizio_fine
    ON spettacoli (sala_id, inizio, fine);
