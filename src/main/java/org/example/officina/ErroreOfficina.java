package org.example.officina;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

class ErroreOfficina extends WebApplicationException {
    ErroreOfficina(int codice, String messaggio) {
        super(Response.status(codice).type(MediaType.APPLICATION_JSON)
                .entity(Map.of("errore", messaggio)).build());
    }
}
