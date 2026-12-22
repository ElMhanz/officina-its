package org.example;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.response.Response;
import jakarta.inject.Inject;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import javax.sql.DataSource;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;

@QuarkusTest
class OfficinaTest {
    @Inject
    DataSource db;

    private String targaFittizia() {
        return "TEST" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private Response entra(String targa, String nome) {
        return given().contentType("application/json")
                .body("""
                      {"targa":"%s","nome":"%s","cognome":"Esempio"}
                      """.formatted(targa, nome)).post("/api/ingressi");
    }

    private Response cambia(long id, String stato) {
        return given().contentType("application/json").body("{\"stato\":\"" + stato + "\"}")
                .patch("/api/ingressi/{id}/stato", id);
    }

    private List<String> targheExcel() throws Exception {
        byte[] file = given().get("/api/ingressi/presenti/export.xlsx").then().statusCode(200)
                .extract().asByteArray();
        try (var libro = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            var foglio = libro.getSheet("Presenti");
            assertEquals("Targa", foglio.getRow(0).getCell(0).getStringCellValue());
            List<String> targhe = new ArrayList<>();
            for (int i = 1; i <= foglio.getLastRowNum(); i++) {
                targhe.add(foglio.getRow(i).getCell(0).getStringCellValue());
            }
            return targhe;
        }
    }

    @Test
    void dueVisiteStessaTarga() throws Exception {
        String targa = targaFittizia();
        long id = entra(targa, "Ada").then().statusCode(201).body("stato", is("ARRIVATO"))
                .extract().jsonPath().getLong("id");
        entra(targa, "Ada").then().statusCode(409);
        cambia(id, "PRONTO").then().statusCode(409);
        cambia(id, "ACCETTATO").then().statusCode(200).body("accettazione", notNullValue());
        cambia(id, "IN_LAVORAZIONE").then().statusCode(200).body("inizio", notNullValue());
        cambia(id, "PRONTO").then().statusCode(200).body("fine", notNullValue());
        given().get("/api/ingressi/presenti").then().body("targa", hasItem(targa));
        assertTrue(targheExcel().contains(targa));
        cambia(id, "RITIRATO").then().statusCode(200).body("ritiro", notNullValue());
        given().get("/api/ingressi/presenti").then().body("targa", not(hasItem(targa)));
        assertFalse(targheExcel().contains(targa));
        long secondo = entra(targa, "Lia").then().statusCode(201).extract().jsonPath().getLong("id");
        assertNotEquals(id, secondo);
        given().get("/api/veicoli/{targa}/storico", targa.toLowerCase()).then().statusCode(200)
                .body("nome", contains("Lia", "Ada")).body("stato", contains("ARRIVATO", "RITIRATO"));
    }

    @Test
    void aiConfiniDelGiornoDiRoma() throws Exception {
        String targa = targaFittizia();
        try (var c = db.getConnection(); var veicolo = c.prepareStatement("INSERT INTO veicolo VALUES (?)");
             var visita = c.prepareStatement("""
                 INSERT INTO ingresso(targa,nome,cognome,entrata,accettazione,inizio,fine,ritiro)
                 SELECT ?, 'Ada', 'Esempio', a, a, a, a, b FROM
                 (VALUES (TIMESTAMPTZ '2026-03-28 22:00+01', TIMESTAMPTZ '2026-03-29 00:00+01'),
                         (TIMESTAMPTZ '2026-03-29 09:00+02', TIMESTAMPTZ '2026-03-29 11:00+02'),
                         (TIMESTAMPTZ '2026-03-30 00:00+02', TIMESTAMPTZ '2026-03-30 12:00+02')) v(a,b)
                 """)) {
            veicolo.setString(1, targa);
            veicolo.executeUpdate();
            visita.setString(1, targa);
            visita.executeUpdate();
        }
        given().queryParam("data", "2026-03-29").get("/api/ingressi").then().statusCode(200)
                .body("findAll { it.targa == '" + targa + "' }", hasSize(1));
        given().queryParam("data", "2026-02-31").get("/api/ingressi").then().statusCode(400);
    }
}
