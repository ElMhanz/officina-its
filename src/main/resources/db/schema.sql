CREATE TABLE veicolo (
    targa varchar(16) PRIMARY KEY
);

CREATE TABLE ingresso (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    targa varchar(16) NOT NULL REFERENCES veicolo(targa),
    nome varchar(80) NOT NULL,
    cognome varchar(80) NOT NULL,
    entrata timestamptz NOT NULL DEFAULT clock_timestamp(),
    accettazione timestamptz,
    inizio timestamptz,
    fine timestamptz,
    ritiro timestamptz,
    CHECK (accettazione >= entrata),
    CHECK (inizio IS NULL OR (accettazione IS NOT NULL AND inizio >= accettazione)),
    CHECK (fine IS NULL OR (inizio IS NOT NULL AND fine >= inizio)),
    CHECK (ritiro IS NULL OR (fine IS NOT NULL AND ritiro >= fine))
);

CREATE UNIQUE INDEX un_ingresso_aperto ON ingresso(targa) WHERE ritiro IS NULL;
CREATE INDEX storico_targa ON ingresso(targa, entrata DESC);
