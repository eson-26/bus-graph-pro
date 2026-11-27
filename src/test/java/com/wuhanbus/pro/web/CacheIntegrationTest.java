package com.wuhanbus.pro.web;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;

import com.wuhanbus.pro.cache.JourneyCache;
import com.wuhanbus.pro.mapper.AppMetaMapper;
import com.wuhanbus.pro.mapper.RouteMapper;
import com.wuhanbus.pro.service.ImportService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CacheIntegrationTest {

    @Autowired
    private org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired
    private JourneyCache cache;
    @Autowired
    private ImportService importService;
    @Autowired
    private RouteMapper routeMapper;
    @Autowired
    private AppMetaMapper appMetaMapper;
    @Autowired
    private StringRedisTemplate redis;

    @BeforeEach
    void reset() throws Exception {
        routeMapper.deleteAllRouteStations();
        routeMapper.deleteAllRoutes();
        appMetaMapper.put("graph_version", "0");
        importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");

        cache.clearL1();
        Set<String> keys = redis.keys("bus:journey:*");
        if (keys != null && !keys.isEmpty()) {
            redis.delete(keys);
        }
    }

    @Test
    void 第二次查询命中L1() throws Exception {
        long miss0 = stat("l1.miss");
        long hit0 = stat("l1.hit");

        getJourney("汉口火车站", "武昌火车站综合体站");
        getJourney("汉口火车站", "武昌火车站综合体站");

        assertTrue(stat("l1.miss") > miss0);
        assertTrue(stat("l1.hit") > hit0);
    }

    @Test
    void 清掉L1后命中L2() throws Exception {
        getJourney("汉口火车站", "武昌火车站综合体站");
        cache.clearL1();

        long hit0 = stat("l2.hit");
        getJourney("汉口火车站", "武昌火车站综合体站");

        assertTrue(stat("l2.hit") > hit0);
    }

    @Test
    void 重导入后版本递增且旧key不再命中() throws Exception {
        getJourney("汉口火车站", "武昌火车站综合体站");

        importService.importFrom(Path.of("data/wuhan_bus.xlsx"), "test");
        long miss0 = stat("l1.miss");

        getJourneyExpectVersion("汉口火车站", "武昌火车站综合体站", 2);
        assertTrue(stat("l1.miss") > miss0);

        assertFalse(redis.keys("bus:journey:v1:*").isEmpty());
        assertFalse(redis.keys("bus:journey:v2:*").isEmpty());
    }

    @Test
    void 空结果也会缓存() throws Exception {
        getJourneyExpect404("汉口火车站", "高新六路康一路站");

        long hit0 = stat("l1.hit");
        getJourneyExpect404("汉口火车站", "高新六路康一路站");

        assertTrue(stat("l1.hit") > hit0);
    }

    private void getJourney(String from, String to) throws Exception {
        mvc.perform(get("/api/v1/journeys").param("from", from).param("to", to))
                .andExpect(status().isOk());
    }

    private void getJourneyExpectVersion(String from, String to, int version) throws Exception {
        mvc.perform(get("/api/v1/journeys").param("from", from).param("to", to))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.graphVersion").value(version));
    }

    private void getJourneyExpect404(String from, String to) throws Exception {
        mvc.perform(get("/api/v1/journeys").param("from", from).param("to", to))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NO_PATH"));
    }

    private long stat(String key) {
        return cache.stats().getOrDefault(key, 0L);
    }
}
