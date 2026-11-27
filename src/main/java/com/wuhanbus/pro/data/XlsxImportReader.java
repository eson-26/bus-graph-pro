package com.wuhanbus.pro.data;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;

import com.wuhanbus.pro.domain.Route;

/**
 * 把 wuhan_bus.xlsx 读成内存结构。
 *
 * <p>两张表：{@code 线路信息}（id / 线路编号 / 起点 / 终点）和
 * {@code 途经站点}（id / 方向 / 序号 / 站名）。脏数据跳过并记警告，不让一行坏数据弄崩导入。
 */
public class XlsxImportReader {

    public ParsedData read(Path xlsx) throws IOException {
        List<String> warnings = new ArrayList<>();
        int rawRows = 0;
        int skippedRows = 0;

        // readOnly=true：xlsx 的 sharedStrings.xml 有损坏，POI 默认以读写模式打开，
        // 关闭时会“修复”并回写，导致每次导入都改掉源文件。只读模式不会碰它。
        try (Workbook wb = WorkbookFactory.create(xlsx.toFile(), null, true)) {
            Sheet metaSheet = wb.getSheet("线路信息");
            Sheet stopSheet = wb.getSheet("途经站点");
            if (metaSheet == null || stopSheet == null) {
                throw new IOException("缺少 线路信息 或 途经站点 工作表: " + xlsx);
            }

            Map<String, String[]> meta = readRouteMeta(metaSheet, warnings);
            Map<String, TreeMap<Integer, String>> grouped = new LinkedHashMap<>();
            DataFormatter fmt = new DataFormatter();

            for (int i = 1; i <= stopSheet.getLastRowNum(); i++) {
                Row row = stopSheet.getRow(i);
                if (row == null) {
                    continue;
                }
                rawRows++;

                String id = text(row.getCell(0), fmt);
                String direction = text(row.getCell(1), fmt);
                String seq = text(row.getCell(2), fmt);
                String name = text(row.getCell(3), fmt);

                if (id.isEmpty() || seq.isEmpty() || name.isEmpty()) {
                    warnings.add("途经站点第 " + (i + 1) + " 行缺字段，已跳过");
                    skippedRows++;
                    continue;
                }
                if (!direction.isEmpty() && !direction.equals("上行")) {
                    warnings.add("途经站点第 " + (i + 1) + " 行方向为 " + direction + "，已跳过");
                    skippedRows++;
                    continue;
                }

                int order;
                try {
                    order = Integer.parseInt(seq);
                } catch (NumberFormatException e) {
                    warnings.add("途经站点第 " + (i + 1) + " 行序号不是整数: " + seq + "，已跳过");
                    skippedRows++;
                    continue;
                }

                TreeMap<Integer, String> stations = grouped.computeIfAbsent(id, k -> new TreeMap<>());
                if (stations.containsValue(name)) {
                    warnings.add("线路 " + id + " 重复站点 " + name + "，已跳过");
                    skippedRows++;
                    continue;
                }
                stations.put(order, name);
            }

            List<Route> routes = new ArrayList<>();
            for (Map.Entry<String, TreeMap<Integer, String>> entry : grouped.entrySet()) {
                List<String> stations = List.copyOf(entry.getValue().values());
                if (stations.size() < 2) {
                    warnings.add("线路 " + entry.getKey() + " 少于 2 站，已丢弃");
                    continue;
                }
                String[] m = meta.get(entry.getKey());
                if (m == null) {
                    warnings.add("线路 " + entry.getKey() + " 缺少线路信息，字段用 ? 代替");
                    m = new String[]{"?", "?", "?"};
                }
                routes.add(new Route(entry.getKey(), m[0], m[1], m[2], stations));
            }

            routes.sort(Comparator.comparing(Route::no));
            return new ParsedData(List.copyOf(routes), List.copyOf(warnings), rawRows, skippedRows);
        }
    }

    /** 第一张表：id -> {线路编号, 起点站, 终点站} */
    private static Map<String, String[]> readRouteMeta(Sheet sheet, List<String> warnings) {
        Map<String, String[]> meta = new LinkedHashMap<>();
        DataFormatter fmt = new DataFormatter();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null) {
                continue;
            }
            String id = text(row.getCell(0), fmt);
            if (id.isEmpty()) {
                continue;
            }
            if (meta.containsKey(id)) {
                warnings.add("线路信息重复 id: " + id + "，保留第一次出现的");
                continue;
            }
            meta.put(id, new String[]{
                    text(row.getCell(1), fmt),
                    text(row.getCell(2), fmt),
                    text(row.getCell(3), fmt)
            });
        }
        return meta;
    }

    private static String text(Cell cell, DataFormatter fmt) {
        return cell == null ? "" : fmt.formatCellValue(cell).trim();
    }
}
