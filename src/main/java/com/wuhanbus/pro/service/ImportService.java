package com.wuhanbus.pro.service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import com.wuhanbus.pro.algo.Graph;
import com.wuhanbus.pro.algo.GraphBuilder;
import com.wuhanbus.pro.data.ImportReport;
import com.wuhanbus.pro.data.ParsedData;
import com.wuhanbus.pro.data.XlsxImportReader;

/** 读 xlsx → 建图 → 事务替换数据库 → 原子切换内存图。 */
@Service
public class ImportService {

    private static final Logger log = LoggerFactory.getLogger(ImportService.class);

    private final XlsxImportReader reader = new XlsxImportReader();
    private final ImportTxService txService;
    private final GraphHolder graphHolder;

    public ImportService(ImportTxService txService, GraphHolder graphHolder) {
        this.txService = txService;
        this.graphHolder = graphHolder;
    }

    public ImportReport importFrom(Path xlsx, String source) throws IOException {
        long t0 = System.currentTimeMillis();

        ParsedData parsed = reader.read(xlsx);
        Graph graph = GraphBuilder.build(parsed.routes());
        int version = txService.replaceAll(parsed.routes(), source, parsed.warnings());

        // 数据库事务已提交，再把查询切到新图
        graphHolder.replace(new GraphSnapshot(graph, version));

        int stations = (int) parsed.routes().stream()
                .flatMap(r -> r.stations().stream())
                .distinct()
                .count();
        long millis = System.currentTimeMillis() - t0;
        log.info("导入完成: {} 条线路, {} 个站, {} 条警告, graphVersion={}, {} ms",
                parsed.routes().size(), stations, parsed.warnings().size(), version, millis);
        return new ImportReport(parsed.routes().size(), stations, parsed.warnings().size(),
                version, millis, parsed.warnings());
    }
}
