package com.wuhanbus.pro.algo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.wuhanbus.pro.data.XlsxImportReader;
import com.wuhanbus.pro.domain.Route;

class TransferFinderTest {

    private static Graph graph;
    private static TransferFinder finder;

    @BeforeAll
    static void load() throws Exception {
        List<Route> routes = new XlsxImportReader().read(Path.of("data/wuhan_bus.xlsx")).routes();
        graph = GraphBuilder.build(routes);
        finder = new TransferFinder(graph);
    }

    @Test
    void 直达优先() {
        Journey j = finder.find("汉口火车站", "武昌火车站综合体站", QueryOptions.defaults()).orElseThrow();
        assertEquals(0, j.transfers());
        assertEquals("10路", j.legs().get(0).route().no());
        assertEquals(j.legs().get(0).stops(), j.totalStops());
    }

    @Test
    void 一次换乘能查到且首尾相接() {
        Journey j = finder.find("汉口火车站", "汉口北大道轨道1号线汉口北站",
                QueryOptions.defaults()).orElseThrow();
        assertEquals(1, j.transfers());
        assertEquals(j.legs().get(0).alight(), j.legs().get(1).board());
    }

    @Test
    void 多次换乘每一段首尾相接() {
        Journey j = finder.find("鲁磨路光谷广场站", "堤角前街公交场站",
                QueryOptions.defaults()).orElseThrow();
        assertTrue(j.transfers() >= 2);
        assertEquals("鲁磨路光谷广场站", j.legs().get(0).board());
        assertEquals("堤角前街公交场站", j.legs().get(j.legs().size() - 1).alight());
        for (int i = 0; i + 1 < j.legs().size(); i++) {
            assertEquals(j.legs().get(i).alight(), j.legs().get(i + 1).board());
            assertTrue(j.legs().get(i).route().contains(j.legs().get(i).alight()));
            assertTrue(j.legs().get(i + 1).route().contains(j.legs().get(i + 1).board()));
        }
    }

    @Test
    void 约束超限返回空() {
        assertTrue(finder.find("汉口火车站", "汉口北大道轨道1号线汉口北站",
                new QueryOptions(0, null, Preference.TRANSFERS)).isEmpty());
        assertTrue(finder.find("汉口火车站", "武昌火车站综合体站",
                new QueryOptions(null, 0, Preference.TRANSFERS)).isEmpty());
    }

    @Test
    void 同站与未知站返回空() {
        assertTrue(finder.find("汉口火车站", "汉口火车站", QueryOptions.defaults()).isEmpty());
        assertTrue(finder.find("不存在站", "汉口火车站", QueryOptions.defaults()).isEmpty());
        assertTrue(finder.find("汉口火车站", "不存在站", QueryOptions.defaults()).isEmpty());
    }

    @Test
    void 不连通返回空() {
        assertTrue(finder.find("汉口火车站", "高新六路康一路站", QueryOptions.defaults()).isEmpty());
        assertEquals(875, finder.reachableFrom("汉口火车站").size());
    }

    @Test
    void 与分层BFS对拍换乘次数() {
        String[][] pairs = {
                {"汉口火车站", "武昌火车站综合体站"},
                {"汉口火车站", "汉口北大道轨道1号线汉口北站"},
                {"临江大道汉阳门站", "单洞路站"},
                {"鲁磨路光谷广场站", "堤角前街公交场站"},
                {"金银潭大道地铁金银潭站", "新生活摩尔城站"},
                {"沌口体育中心停车场站", "汉口火车站"},
        };
        for (String[] p : pairs) {
            int expected = 暴力最少换乘(p[0], p[1]);
            int actual = finder.find(p[0], p[1], QueryOptions.defaults())
                    .map(Journey::transfers).orElse(-1);
            assertEquals(expected, actual, p[0] + " -> " + p[1]);
        }
    }

    @Test
    void 站数优先不会比换乘优先更远() {
        QueryOptions byStops = new QueryOptions(null, null, Preference.STOPS);
        for (String[] p : new String[][]{
                {"汉口火车站", "武昌火车站综合体站"},
                {"鲁磨路光谷广场站", "堤角前街公交场站"},
                {"金银潭大道地铁金银潭站", "新生活摩尔城站"}}) {
            Optional<Journey> a = finder.find(p[0], p[1], QueryOptions.defaults());
            Optional<Journey> b = finder.find(p[0], p[1], byStops);
            assertTrue(a.isPresent() && b.isPresent());
            assertTrue(b.get().totalStops() <= a.get().totalStops(),
                    p[0] + " -> " + p[1] + " 站数优先反而更远");
        }
    }

    /** 暴力分层 BFS：只算最少换乘次数，用来交叉验证 Dijkstra。 */
    private static int 暴力最少换乘(String from, String to) {
        if (from.equals(to)) {
            return 0;
        }
        Set<String> seen = new HashSet<>();
        List<String> frontier = new ArrayList<>();
        seen.add(from);
        for (Route r : graph.routesThrough(from)) {
            for (String s : r.stations()) {
                if (seen.add(s)) {
                    frontier.add(s);
                }
            }
        }
        if (seen.contains(to)) {
            return 0;
        }
        int level = 0;
        while (!frontier.isEmpty()) {
            List<String> next = new ArrayList<>();
            for (String s : frontier) {
                for (Route r : graph.routesThrough(s)) {
                    for (String t : r.stations()) {
                        if (seen.add(t)) {
                            next.add(t);
                        }
                    }
                }
            }
            level++;
            if (seen.contains(to)) {
                return level;
            }
            frontier = next;
        }
        return -1;
    }
}
