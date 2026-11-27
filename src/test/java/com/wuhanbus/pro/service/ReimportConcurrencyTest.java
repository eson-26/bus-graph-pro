package com.wuhanbus.pro.service;

import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.wuhanbus.pro.algo.QueryOptions;
import com.wuhanbus.pro.mapper.AppMetaMapper;
import com.wuhanbus.pro.mapper.RouteMapper;

@SpringBootTest
@ActiveProfiles("test")
class ReimportConcurrencyTest {

    @Autowired
    private JourneyService journeyService;
    @Autowired
    private ImportService importService;
    @Autowired
    private RouteMapper routeMapper;
    @Autowired
    private AppMetaMapper appMetaMapper;

    @BeforeEach
    void reset() throws Exception {
        routeMapper.deleteAllRouteStations();
        routeMapper.deleteAllRoutes();
        appMetaMapper.put("graph_version", "0");
        importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");
    }

    @Test
    void 重导入期间查询不报错() throws Exception {
        int threads = 8;
        int queriesPerThread = 30;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();
        List<Future<?>> futures = new ArrayList<>();

        for (int t = 0; t < threads; t++) {
            futures.add(pool.submit(() -> {
                start.await();
                for (int i = 0; i < queriesPerThread; i++) {
                    try {
                        journeyService.query("汉口火车站", "武昌火车站综合体站", QueryOptions.defaults());
                    } catch (Throwable e) {
                        failure.compareAndSet(null, e);
                    }
                }
                return null;
            }));
        }

        start.countDown();
        for (int i = 0; i < 3; i++) {
            importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");
        }

        pool.shutdown();
        pool.awaitTermination(30, TimeUnit.SECONDS);
        for (Future<?> future : futures) {
            future.get();
        }

        assertNull(failure.get(), () -> "查询线程异常: " + failure.get());
    }
}
