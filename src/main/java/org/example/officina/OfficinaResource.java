package org.example.officina;

import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

@Path("/api")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class OfficinaResource {
    @Inject
    IngressiRepository ingressi;

    public record Arrivo(String targa, String nome, String cognome) {}
    public record Cambio(Stato stato) {}

    @POST
    @Path("/ingressi")
    public Response apri(Arrivo dati) throws SQLException {
        if (dati == null) throw new ErroreOfficina(400, "Indicare targa, nome e cognome");
        var visita = ingressi.apri(targa(dati.targa()), testo(dati.nome()), testo(dati.cognome()));
        return Response.status(201).entity(visita).build();
    }

    @PATCH
    @Path("/ingressi/{id}/stato")
    public Ingresso avanza(@PathParam("id") long id, Cambio cambio) throws SQLException {
        if (cambio == null || cambio.stato() == null) throw new ErroreOfficina(400, "Indicare lo stato");
        return ingressi.avanza(id, cambio.stato());
    }

    @GET
    @Path("/ingressi/presenti")
    public List<Ingresso> presenti() throws SQLException {
        return ingressi.presenti();
    }

    @GET
    @Path("/veicoli/{targa}/storico")
    public List<Ingresso> storico(@PathParam("targa") String valore) throws SQLException {
        return ingressi.storico(targa(valore));
    }

    @GET
    @Path("/ingressi")
    public List<Ingresso> nelGiorno(@QueryParam("data") String data) throws SQLException {
        if (data == null) throw new ErroreOfficina(400, "Specificare data nel formato AAAA-MM-GG");
        try {
            return ingressi.nelGiorno(LocalDate.parse(data));
        } catch (DateTimeParseException e) {
            throw new ErroreOfficina(400, "Data non valida, usare AAAA-MM-GG");
        }
    }

    @GET
    @Path("/ingressi/presenti/export.xlsx")
    @Produces(ElencoExcel.FORMATO)
    public Response excel() throws SQLException, IOException {
        return Response.ok(ElencoExcel.scrivi(ingressi.presenti()), ElencoExcel.FORMATO)
                .header("Content-Disposition", "attachment; filename=presenti.xlsx").build();
    }

    private static String testo(String valore) {
        if (valore == null || valore.isBlank() || valore.strip().length() > 80) {
            throw new ErroreOfficina(400, "Nome e cognome devono contenere da 1 a 80 caratteri");
        }
        return valore.strip();
    }

    private static String targa(String valore) {
        if (valore == null || !valore.strip().matches("[a-zA-Z0-9]{1,16}")) {
            throw new ErroreOfficina(400, "Usare da 1 a 16 lettere o cifre per la targa");
        }
        return valore.strip().toUpperCase(Locale.ROOT);
    }
}
