CREATE TABLE prenotazione_evento (
    id                  uuid            NOT NULL,
    version             bigint,

    ragione_sociale     varchar(255)    NOT NULL,
    email_referente     varchar(255)    NOT NULL,

    inizio              timestamptz(6)  NOT NULL,
    fine                timestamptz(6)  NOT NULL,
    numero_partecipanti integer         NOT NULL,
    stato               varchar(255)    NOT NULL,

    sala_id             uuid,
    allocazione_id      uuid,
    scadenza_opzione    timestamptz(6),

    totale_centesimi    bigint,
    acconto_centesimi   bigint,
    valido_fino         timestamptz(6),

    creata_il           timestamptz(6)  NOT NULL,

    CONSTRAINT pk_prenotazione_evento PRIMARY KEY (id),
    CONSTRAINT ck_prenotazione_evento_stato CHECK (stato IN (
        'RICHIESTA', 'NON_DISPONIBILE', 'PREVENTIVO_EMESSO', 'RIFIUTATA',
        'SCADUTA', 'ACCONTO_PAGATO', 'CONFERMATA', 'ANNULLATA'))
);

CREATE TABLE prenotazione_evento_servizi (
    prenotazione_id     uuid            NOT NULL,
    servizio            varchar(255)    NOT NULL,

    CONSTRAINT pk_prenotazione_evento_servizi PRIMARY KEY (prenotazione_id, servizio),
    CONSTRAINT fk_prenotazione_evento_servizi_prenotazione
        FOREIGN KEY (prenotazione_id) REFERENCES prenotazione_evento (id),
    CONSTRAINT ck_prenotazione_evento_servizi_servizio CHECK (servizio IN (
        'SUPPORTO_TECNICO', 'COFFEE_BREAK'))
);
