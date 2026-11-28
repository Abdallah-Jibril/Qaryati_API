package ps.qaryati.api.audit.api;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import ps.qaryati.api.audit.domain.AuditLogEntry;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuditLogWorkbookTest
{
    @Test
    void writesSortableAuditTimestampsAndReadableColumnStyles() throws IOException
    {
        UUID id = UUID.fromString("71fe4d9e-5897-4b36-96e7-cecce1068975");
        AuditLogEntry entry = new AuditLogEntry(id, Instant.parse("2026-01-01T14:32:48Z"),
                null, "SYSTEM", null, "VILLAGE_ARCHIVED", "SUCCESS", null, "قرية تجريبية", null);
        byte[] bytes = AuditLogWorkbook.encode(List.of(entry, entry));

        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes)))
        {
            var sheet = workbook.getSheet("Audit Logs");
            var timeHeader = sheet.getRow(0).getCell(0);
            assertEquals("Occurred At (UTC)", timeHeader.getStringCellValue());
            assertTrue(workbook.getFontAt(timeHeader.getCellStyle().getFontIndex()).getBold());
            assertTrue(sheet.getColumnWidth(9) >= 40 * 256);
            assertEquals(BorderStyle.THIN, timeHeader.getCellStyle().getBorderRight());
            assertEquals(1, sheet.getPaneInformation().getHorizontalSplitPosition());
            assertEquals("A1:J3", sheet.getCTWorksheet().getAutoFilter().getRef());
            sheet.forEach(row -> row.forEach(cell -> {
                var style = cell.getCellStyle();
                assertEquals(HorizontalAlignment.CENTER, style.getAlignment(), cell.getAddress().formatAsString());
                assertEquals(VerticalAlignment.CENTER, style.getVerticalAlignment(), cell.getAddress().formatAsString());
            }));

            var firstTime = sheet.getRow(1).getCell(0);
            var secondTime = sheet.getRow(2).getCell(0);
            assertEquals(CellType.NUMERIC, firstTime.getCellType());
            assertTrue(DateUtil.isCellDateFormatted(firstTime));
            assertEquals(LocalDateTime.of(2026, 1, 1, 14, 32, 48), firstTime.getLocalDateTimeCellValue());
            assertEquals(BorderStyle.THIN, firstTime.getCellStyle().getBorderRight());
            assertNotEquals(firstTime.getCellStyle().getIndex(), secondTime.getCellStyle().getIndex());
            assertEquals("", sheet.getRow(1).getCell(5).getStringCellValue());
            assertEquals("قرية تجريبية", sheet.getRow(1).getCell(7).getStringCellValue());
        }
    }
}
