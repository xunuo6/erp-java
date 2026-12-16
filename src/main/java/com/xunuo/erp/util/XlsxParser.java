package com.xunuo.erp.util;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayInputStream;
import java.util.*;

/** Excel(.xlsx) 解析：返回 List<行Map>，行为与 Python openpyxl 版一致 */
public final class XlsxParser {
    private XlsxParser() {}

    public static List<Map<String, String>> parse(byte[] content) {
        List<Map<String, String>> rows = new ArrayList<>();
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            Sheet sheet = wb.getSheetAt(0);
            if (sheet.getPhysicalNumberOfRows() == 0) return rows;
            Row headerRow = sheet.getRow(0);
            List<String> headers = new ArrayList<>();
            if (headerRow != null) {
                for (Cell cell : headerRow) {
                    headers.add(cellValue(cell).replace("\uFEFF", "").trim());
                }
            }
            for (int i = 1; i <= sheet.getLastRowNum(); i++) {
                Row row = sheet.getRow(i);
                if (row == null) continue;
                Map<String, String> map = new LinkedHashMap<>();
                int j = 0;
                for (Cell cell : row) {
                    String h = j < headers.size() ? headers.get(j) : "";
                    if (!h.isEmpty()) map.put(h, cellValue(cell));
                    j++;
                }
                if (!map.isEmpty()) rows.add(map);
            }
        } catch (Exception e) {
            throw new RuntimeException("Excel解析失败: " + e.getMessage(), e);
        }
        return rows;
    }

    private static String cellValue(Cell cell) {
        if (cell == null) return "";
        switch (cell.getCellType()) {
            case STRING: return cell.getStringCellValue();
            case NUMERIC:
                if (DateUtil.isCellDateFormatted(cell)) return cell.toString();
                double v = cell.getNumericCellValue();
                return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
            case BOOLEAN: return String.valueOf(cell.getBooleanCellValue());
            case FORMULA:
                try { return String.valueOf(cell.getNumericCellValue()); }
                catch (Exception e) { return cell.getStringCellValue(); }
            default: return "";
        }
    }
}
