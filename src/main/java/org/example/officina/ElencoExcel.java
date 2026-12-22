package org.example.officina;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.List;

final class ElencoExcel {
    static final String FORMATO = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    static byte[] scrivi(List<Ingresso> ingressi) throws IOException {
        try (Workbook libro = new XSSFWorkbook(); var bytes = new ByteArrayOutputStream()) {
            Sheet foglio = libro.createSheet("Presenti");
            String[] titoli = {"Targa", "Nome", "Cognome", "Stato", "Ingresso", "Accettazione",
                    "Inizio lavorazione", "Fine lavorazione", "Ritiro"};
            Row header = foglio.createRow(0);
            for (int i = 0; i < titoli.length; i++) {
                header.createCell(i).setCellValue(titoli[i]);
                foglio.setColumnWidth(i, 22 * 256);
            }
            CellStyle data = libro.createCellStyle();
            data.setDataFormat(libro.createDataFormat().getFormat("dd/mm/yyyy hh:mm:ss"));
            int indice = 1;
            for (Ingresso v : ingressi) {
                Row r = foglio.createRow(indice++);
                r.createCell(0).setCellValue(v.targa());
                r.createCell(1).setCellValue(v.nome());
                r.createCell(2).setCellValue(v.cognome());
                r.createCell(3).setCellValue(v.getStato().name());
                OffsetDateTime[] orari = {v.entrata(), v.accettazione(), v.inizio(), v.fine(), v.ritiro()};
                for (int i = 0; i < orari.length; i++) {
                    if (orari[i] == null) continue;
                    Cell cella = r.createCell(4 + i);
                    cella.setCellValue(orari[i].atZoneSameInstant(IngressiRepository.FUSO).toLocalDateTime());
                    cella.setCellStyle(data);
                }
            }
            foglio.createFreezePane(0, 1);
            libro.write(bytes);
            return bytes.toByteArray();
        }
    }
}
