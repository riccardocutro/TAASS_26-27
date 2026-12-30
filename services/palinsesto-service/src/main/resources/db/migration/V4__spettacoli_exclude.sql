ALTER TABLE spettacoli
    ADD CONSTRAINT ex_spettacoli_sala_intervallo
        EXCLUDE USING gist (
        sala_id WITH =,
        tstzrange(inizio, fine, '[)') WITH &&
        )
        WHERE (stato = 'PROGRAMMATO');
