package com.wuhanbus.pro;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/** 打包文件的静态检查：Docker 镜像必须带上首次启动要导入的种子数据。 */
class DeploymentFilesTest {

    @Test
    void Docker镜像包含种子数据() throws Exception {
        String dockerfile = Files.readString(Path.of("Dockerfile"));

        assertTrue(dockerfile.contains("COPY data data"),
                "构建阶段要把 data/ 复制进镜像，否则空库启动时自动导入找不到 xlsx");
        assertTrue(dockerfile.contains("COPY --from=build /src/data /app/data"),
                "运行阶段要保留 data/，因为 DataBootstrap 默认读 data/wuhan_bus.xlsx");
    }
}
