package org.example.officina;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import javax.sql.DataSource;
import java.sql.*;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@ApplicationScoped
public class IngressiRepository {
    static final ZoneId FUSO = ZoneId.of("Europe/Rome");

    @Inject
    DataSource db;

    @Transactional
    public Ingresso apri(String targa, String nome, String cognome) throws SQLException {
        try (Connection c = db.getConnection();
             PreparedStatement veicolo = c.prepareStatement(
                     "INSERT INTO veicolo(targa) VALUES (?) ON CONFLICT (targa) DO NOTHING");
             PreparedStatement ingresso = c.prepareStatement("""
                     INSERT INTO ingresso(targa, nome, cognome) VALUES (?, ?, ?)
                     ON CONFLICT (targa) WHERE ritiro IS NULL DO NOTHING RETURNING *
                     """)) {
            veicolo.setString(1, targa);
            veicolo.executeUpdate();
            ingresso.setString(1, targa);
            ingresso.setString(2, nome);
            ingresso.setString(3, cognome);
            try (ResultSet rs = ingresso.executeQuery()) {
                if (!rs.next()) throw new ErroreOfficina(409, "Il veicolo ha già un ingresso aperto");
                return leggi(rs);
            }
        }
    }

    @Transactional
    public Ingresso avanza(long id, Stato richiesto) throws SQLException {
        String modifica = switch (richiesto) {
            case ACCETTATO -> "SET accettazione = clock_timestamp() WHERE accettazione IS NULL";
            case IN_LAVORAZIONE -> "SET inizio = clock_timestamp() WHERE accettazione IS NOT NULL AND inizio IS NULL";
            case PRONTO -> "SET fine = clock_timestamp() WHERE inizio IS NOT NULL AND fine IS NULL";
            case RITIRATO -> "SET ritiro = clock_timestamp() WHERE fine IS NOT NULL AND ritiro IS NULL";
            case ARRIVATO -> null;
        };
        try (Connection c = db.getConnection()) {
            if (modifica != null) {
                try (PreparedStatement ps = c.prepareStatement("UPDATE ingresso " + modifica + " AND id = ? RETURNING *")) {
                    ps.setLong(1, id);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) return leggi(rs);
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement("SELECT id FROM ingresso WHERE id = ?")) {
                ps.setLong(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) throw new ErroreOfficina(404, "Ingresso inesistente");
                }
            }
            throw new ErroreOfficina(409, "Passaggio di stato non consentito");
        }
    }

    public List<Ingresso> presenti() throws SQLException {
        return cerca("ritiro IS NULL");
    }

    public List<Ingresso> storico(String targa) throws SQLException {
        return cerca("targa = ?", targa);
    }

    public List<Ingresso> nelGiorno(LocalDate data) throws SQLException {
        var da = data.atStartOfDay(FUSO).toOffsetDateTime();
        var fino = data.plusDays(1).atStartOfDay(FUSO).toOffsetDateTime();
        return cerca("entrata < ? AND (ritiro IS NULL OR ritiro > ?)", fino, da);
    }

    private List<Ingresso> cerca(String condizione, Object... parametri) throws SQLException {
        String sql = "SELECT * FROM ingresso WHERE " + condizione + " ORDER BY entrata DESC, id DESC";
        try (Connection c = db.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < parametri.length; i++) ps.setObject(i + 1, parametri[i]);
            try (ResultSet rs = ps.executeQuery()) {
                List<Ingresso> ingressi = new ArrayList<>();
                while (rs.next()) ingressi.add(leggi(rs));
                return ingressi;
            }
        }
    }

    private static Ingresso leggi(ResultSet rs) throws SQLException {
        return new Ingresso(rs.getLong("id"), rs.getString("targa"), rs.getString("nome"),
                rs.getString("cognome"), rs.getObject("entrata", OffsetDateTime.class),
                rs.getObject("accettazione", OffsetDateTime.class), rs.getObject("inizio", OffsetDateTime.class),
                rs.getObject("fine", OffsetDateTime.class), rs.getObject("ritiro", OffsetDateTime.class));
    }
}
