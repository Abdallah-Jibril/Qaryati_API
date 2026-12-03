package ps.qaryati.api.audit.api;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFColor;
import ps.qaryati.api.audit.domain.AuditLogEntry;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/** Encodes filtered audit events as a formatted Excel workbook. */
final class AuditLogWorkbook
{
    private static final String[] HEADERS = {
            "Occurred At (UTC)", "Action", "Outcome", "Actor Type", "Actor Role", "Actor ID",
            "Village ID", "Resource Type", "Resource ID", "Audit Entry ID"
    };
    private static final int[] COLUMN_WIDTHS = {27, 35, 15, 24, 16, 42, 42, 29, 42, 42};

    /** Initializes an audit log workbook. */
    private AuditLogWorkbook()
    {
    }

    /**
     * Writes the styled audit workbook and returns its Excel bytes.
     * The bounded export streams rows through plain temporary XML before writing the compressed XLSX.
     *
     * @param entries the entries included in this operation
     * @return the resulting byte[]
     * @throws IOException if the operation cannot be completed
     */
    static byte[] encode(List<AuditLogEntry> entries) throws IOException
    {
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(100))
        {
            Sheet sheet = workbook.createSheet("Audit Logs");
            sheet.setDisplayGridlines(false);
            sheet.setDefaultRowHeightInPoints(20);
            sheet.setZoom(85);
            sheet.createFreezePane(1, 1);

            writeHeader(workbook, sheet);
            writeEntries(workbook, sheet, entries);
            sheet.setAutoFilter(new CellRangeAddress(0, entries.size(), 0, HEADERS.length - 1));

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            workbook.write(output);
            return output.toByteArray();
        }
    }

    /**
     * Writes header for the audit log workbook.
     *
     * @param workbook the workbook supplied to this operation
     * @param sheet the sheet supplied to this operation
     */
    private static void writeHeader(SXSSFWorkbook workbook, Sheet sheet)
    {
        XSSFCellStyle style = borderedStyle(workbook, "21584A");
        short white = IndexedColors.WHITE.getIndex();
        style.setLeftBorderColor(white);
        style.setRightBorderColor(white);
        var font = workbook.createFont();
        font.setBold(true);
        font.setColor(white);
        style.setFont(font);

        Row header = sheet.createRow(0);
        header.setHeightInPoints(27);
        for (int column = 0; column < HEADERS.length; column++)
        {
            sheet.setColumnWidth(column, COLUMN_WIDTHS[column] * 256);
            Cell cell = header.createCell(column);
            cell.setCellStyle(style);
            cell.setCellValue(HEADERS[column]);
        }
    }

    /**
     * Writes entries for the audit log workbook.
     *
     * @param workbook the workbook supplied to this operation
     * @param sheet the sheet supplied to this operation
     * @param entries the entries included in this operation
     */
    private static void writeEntries(SXSSFWorkbook workbook, Sheet sheet, List<AuditLogEntry> entries)
    {
        CellStyle plain = borderedStyle(workbook, "FFFFFF");
        CellStyle striped = borderedStyle(workbook, "EDF5F0");
        short dateFormat = workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm:ss");
        CellStyle plainTime = timestampStyle(workbook, plain, dateFormat);
        CellStyle stripedTime = timestampStyle(workbook, striped, dateFormat);

        for (int index = 0; index < entries.size(); index++)
        {
            boolean alternate = index % 2 == 1;
            writeEntry(sheet.createRow(index + 1), entries.get(index),
                    alternate ? striped : plain, alternate ? stripedTime : plainTime);
        }
    }

    /**
     * Writes entry for the audit log workbook.
     *
     * @param row the database row to read
     * @param entry the entry supplied to this operation
     * @param style the style supplied to this operation
     * @param timestampStyle the timestamp style supplied to this operation
     */
    private static void writeEntry(Row row, AuditLogEntry entry, CellStyle style, CellStyle timestampStyle)
    {
        Cell timestamp = row.createCell(0);
        timestamp.setCellStyle(timestampStyle);
        timestamp.setCellValue(LocalDateTime.ofInstant(entry.occurredAt(), ZoneOffset.UTC));

        Object[] values = {
                entry.action(), entry.outcome(), entry.actorType(), entry.actorRole(), entry.actorId(),
                entry.villageId(), entry.resourceType(), entry.resourceId(), entry.id()
        };
        for (int column = 0; column < values.length; column++)
        {
            Cell cell = row.createCell(column + 1);
            cell.setCellStyle(style);
            cell.setCellValue(Objects.toString(values[column], ""));
        }
    }

    /**
     * Builds the cell style for alignment and visible table borders.
     *
     * @param workbook the workbook supplied to this operation
     * @param fill the fill supplied to this operation
     * @return the resulting xssf cell style
     */
    private static XSSFCellStyle borderedStyle(SXSSFWorkbook workbook, String fill)
    {
        XSSFCellStyle style = workbook.getXSSFWorkbook().createCellStyle();
        style.setFillForegroundColor(new XSSFColor(HexFormat.of().parseHex(fill)));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderTop(BorderStyle.THIN);
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        short borderColor = IndexedColors.GREY_40_PERCENT.getIndex();
        style.setTopBorderColor(borderColor);
        style.setBottomBorderColor(borderColor);
        style.setLeftBorderColor(borderColor);
        style.setRightBorderColor(borderColor);
        return style;
    }

    /**
     * Builds the date-time cell style used in the audit workbook.
     *
     * @param workbook the workbook supplied to this operation
     * @param base the base supplied to this operation
     * @param dateFormat the date format supplied to this operation
     * @return the resulting cell style
     */
    private static CellStyle timestampStyle(SXSSFWorkbook workbook, CellStyle base, short dateFormat)
    {
        CellStyle style = workbook.createCellStyle();
        style.cloneStyleFrom(base);
        style.setDataFormat(dateFormat);
        return style;
    }
}
