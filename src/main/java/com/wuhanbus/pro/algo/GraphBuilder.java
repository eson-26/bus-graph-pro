package com.wuhanbus.pro.algo;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

import com.wuhanbus.pro.domain.Route;

/** 从线路列表构建不可变图，并用并查集算连通分量。 */
public final class GraphBuilder {

    private GraphBuilder() {
    }

    public static Graph build(List<Route> routes) {
        Map<String, List<Route>> raw = new LinkedHashMap<>();
        for (Route r : routes) {
            // 同一条线里重复的站名只登记一次，否则换乘时会出现假分支
            for (String station : new LinkedHashSet<>(r.stations())) {
                raw.computeIfAbsent(station, k -> new ArrayList<>()).add(r);
            }
        }

        Map<String, List<Route>> frozen = new LinkedHashMap<>();
        raw.forEach((station, list) -> frozen.put(station, List.copyOf(list)));

        Map<String, String> parent = new HashMap<>();
        for (String station : frozen.keySet()) {
            parent.put(station, station);
        }
        for (Route r : routes) {
            List<String> stations = r.stations();
            for (int i = 1; i < stations.size(); i++) {
                union(parent, stations.get(0), stations.get(i));
            }
        }

        Map<String, Integer> sizes = new HashMap<>();
        for (String station : frozen.keySet()) {
            sizes.merge(find(parent, station), 1, Integer::sum);
        }
        List<Integer> componentSizes = sizes.values().stream().sorted().toList();

        return new Graph(frozen, List.copyOf(frozen.keySet()), componentSizes);
    }

    private static String find(Map<String, String> parent, String x) {
        String root = x;
        while (!parent.get(root).equals(root)) {
            root = parent.get(root);
        }
        // 路径压缩
        String cur = x;
        while (!parent.get(cur).equals(root)) {
            String next = parent.get(cur);
            parent.put(cur, root);
            cur = next;
        }
        return root;
    }

    private static void union(Map<String, String> parent, String a, String b) {
        String ra = find(parent, a);
        String rb = find(parent, b);
        if (!ra.equals(rb)) {
            parent.put(ra, rb);
        }
    }
}
