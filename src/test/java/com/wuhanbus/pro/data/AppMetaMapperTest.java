package com.wuhanbus.pro.data;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import com.wuhanbus.pro.mapper.AppMetaMapper;

@SpringBootTest
@ActiveProfiles("test")
class AppMetaMapperTest {

    @Autowired
    private AppMetaMapper appMetaMapper;

    @Test
    void 并发自增不丢版本() throws Exception {
        appMetaMapper.put("graph_version", "0");

        int threads = 16;
        int incrementsPerThread = 5;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();

        for (int t = 0; t < threads; t++) {
            futures.add(pool.submit(() -> {
                start.await();
                for (int i = 0; i < incrementsPerThread; i++) {
                    appMetaMapper.increment("graph_version");
                }
                return null;
            }));
        }

        start.countDown();
        pool.shutdown();
        pool.awaitTermination(30, TimeUnit.SECONDS);
        for (Future<?> future : futures) {
            future.get();
        }

        assertEquals(threads * incrementsPerThread,
                Integer.parseInt(appMetaMapper.get("graph_version")));
    }
}
