package org.example.officina;

import java.time.OffsetDateTime;

public record Ingresso(long id, String targa, String nome, String cognome,
                       OffsetDateTime entrata, OffsetDateTime accettazione,
                       OffsetDateTime inizio, OffsetDateTime fine, OffsetDateTime ritiro) {

    public Stato getStato() {
        if (ritiro != null) return Stato.RITIRATO;
        if (fine != null) return Stato.PRONTO;
        if (inizio != null) return Stato.IN_LAVORAZIONE;
        if (accettazione != null) return Stato.ACCETTATO;
        return Stato.ARRIVATO;
    }
}
