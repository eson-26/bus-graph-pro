package com.wuhanbus.pro.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import com.wuhanbus.pro.domain.Route;

class XlsxImportReaderTest {

    private final XlsxImportReader reader = new XlsxImportReader();

    @Test
    void 真实数据规模与唯一性() throws Exception {
        var data = reader.read(Path.of("data/wuhan_bus.xlsx"));

        assertEquals(65, data.routes().size());
        assertEquals(923, data.routes().stream()
                .flatMap(r -> r.stations().stream()).distinct().count());
        assertEquals(65, data.routes().stream().map(Route::id).distinct().count());
        assertEquals(65, data.routes().stream().map(Route::no).distinct().count());
        assertTrue(data.routes().stream().allMatch(r -> r.stations().size() >= 2));
        assertTrue(data.warnings().isEmpty(), () -> "意外警告: " + data.warnings());
    }

    @Test
    void 脏行被跳过并记警告() throws Exception {
        Path tmp = Files.createTempFile("dirty", ".xlsx");
        try (Workbook wb = new XSSFWorkbook()) {
            Sheet meta = wb.createSheet("线路信息");
            Row metaHeader = meta.createRow(0);
            for (int i = 0; i < 4; i++) {
                metaHeader.createCell(i).setCellValue(List.of("id", "线路编号", "起点站", "终点站").get(i));
            }
            Row route = meta.createRow(1);
            route.createCell(0).setCellValue("1");
            route.createCell(1).setCellValue("1路");
            route.createCell(2).setCellValue("甲站");
            route.createCell(3).setCellValue("乙站");

            Sheet stops = wb.createSheet("途经站点");
            Row stopsHeader = stops.createRow(0);
            for (int i = 0; i < 4; i++) {
                stopsHeader.createCell(i).setCellValue(List.of("id", "方向", "站点序号", "站点名称").get(i));
            }
            writeStop(stops.createRow(1), "1", "上行", "1", "甲站");
            writeStop(stops.createRow(2), "1", "上行", "2", "乙站");
            writeStop(stops.createRow(3), "1", "上行", "x", "丙站");

            try (OutputStream out = Files.newOutputStream(tmp)) {
                wb.write(out);
            }
        }

        var data = reader.read(tmp);

        assertEquals(1, data.routes().size());
        assertEquals(List.of("甲站", "乙站"), data.routes().get(0).stations());
        assertFalse(data.warnings().isEmpty());
        assertTrue(data.skippedRows() >= 1);
    }

    @Test
    void 读取不会修改源文件() throws Exception {
        Path file = Path.of("data/wuhan_bus.xlsx");
        byte[] before = Files.readAllBytes(file);

        reader.read(file);

        byte[] after = Files.readAllBytes(file);
        org.junit.jupiter.api.Assertions.assertArrayEquals(before, after,
                "导入只能读 xlsx，不能把源文件改掉");
    }

    private static void writeStop(Row row, String id, String direction, String seq, String name) {
        row.createCell(0).setCellValue(id);
        row.createCell(1).setCellValue(direction);
        row.createCell(2).setCellValue(seq);
        row.createCell(3).setCellValue(name);
    }
}
