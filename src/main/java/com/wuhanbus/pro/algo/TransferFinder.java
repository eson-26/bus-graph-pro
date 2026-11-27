package com.wuhanbus.pro.algo;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

import com.wuhanbus.pro.domain.Route;

/**
 * 换乘查询。状态是「在 X 站、正坐着 R 路」，优先级按查询偏好做字典序。
 *
 * <p>必须把线路放进状态，否则分不清「接着坐」和「要换乘」。
 * 继续坐的代价是站数，换乘的代价是换乘次数；两个代价都非负、可累加，
 * 所以字典序 Dijkstra 的结果就是「先换乘最少，其次站数最少」（或反过来）。
 */
public class TransferFinder {

    private final Graph graph;

    public TransferFinder(Graph graph) {
        this.graph = graph;
    }

    public Optional<Journey> find(String from, String to, QueryOptions options) {
        if (from == null || to == null || from.equals(to)) {
            return Optional.empty();
        }
        if (!graph.hasStation(from) || !graph.hasStation(to)) {
            return Optional.empty();
        }

        Comparator<Label> cmp = options.preference() == Preference.STOPS
                ? Comparator.comparingInt(Label::stops).thenComparingInt(Label::transfers)
                : Comparator.comparingInt(Label::transfers).thenComparingInt(Label::stops);

        Map<State, Label> best = new HashMap<>();
        PriorityQueue<Node> queue = new PriorityQueue<>(Comparator.comparing(Node::label, cmp));

        for (Route r : graph.routesThrough(from)) {
            Node start = new Node(new State(from, r), new Label(0, 0), null);
            best.put(start.state(), start.label());
            queue.add(start);
        }

        while (!queue.isEmpty()) {
            Node cur = queue.poll();

            Label known = best.get(cur.state());
            if (known != null && cmp.compare(cur.label(), known) > 0) {
                continue; // 堆里留下的过期标签
            }

            String here = cur.state().station();
            if (here.equals(to)) {
                return Optional.of(toJourney(cur));
            }

            Route route = cur.state().route();

            // ① 继续坐：一次能到这条线上的任何一站
            int i0 = route.indexOf(here);
            for (int i = 0; i < route.stations().size(); i++) {
                if (i == i0) {
                    continue;
                }
                int stops = cur.label().stops() + Math.abs(i - i0);
                if (options.maxStops() != null && stops > options.maxStops()) {
                    continue;
                }
                Node next = new Node(
                        new State(route.stations().get(i), route),
                        new Label(cur.label().transfers(), stops),
                        cur);
                relax(queue, best, next, cmp);
            }

            // ② 在本站换乘：站数不变，换乘次数 +1
            for (Route other : graph.routesThrough(here)) {
                if (other.id().equals(route.id())) {
                    continue;
                }
                int transfers = cur.label().transfers() + 1;
                if (options.maxTransfers() != null && transfers > options.maxTransfers()) {
                    continue;
                }
                Node next = new Node(
                        new State(here, other),
                        new Label(transfers, cur.label().stops()),
                        cur);
                relax(queue, best, next, cmp);
            }
        }
        return Optional.empty();
    }

    /** 直接枚举版本，留作对照。 */
    public Optional<Journey> findDirect(String from, String to) {
        Route best = null;
        for (Route r : graph.routesThrough(from)) {
            if (!r.contains(to)) {
                continue;
            }
            if (best == null || r.stopCount(from, to) < best.stopCount(from, to)) {
                best = r;
            }
        }
        if (best == null) {
            return Optional.empty();
        }
        return Optional.of(new Journey(List.of(new Leg(best, from, to))));
    }

    /** 只换一次车的暴力版本，留作对照。 */
    public Optional<Journey> findOneTransfer(String from, String to) {
        Journey best = null;
        for (Route r1 : graph.routesThrough(from)) {
            for (String x : r1.stations()) {
                if (x.equals(from) || x.equals(to)) {
                    continue;
                }
                List<Route> viaX = graph.routesThrough(x);
                if (viaX.size() < 2) {
                    continue;
                }
                for (Route r2 : viaX) {
                    if (r2.id().equals(r1.id()) || !r2.contains(to)) {
                        continue;
                    }
                    Journey candidate = new Journey(List.of(
                            new Leg(r1, from, x),
                            new Leg(r2, x, to)));
                    if (best == null || candidate.totalStops() < best.totalStops()) {
                        best = candidate;
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /** 从 from 出发能到多少个站（不计代价的普通 BFS）。 */
    public Set<String> reachableFrom(String from) {
        Set<String> seen = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        if (!graph.hasStation(from)) {
            return seen;
        }
        seen.add(from);
        queue.add(from);
        while (!queue.isEmpty()) {
            String station = queue.poll();
            for (Route r : graph.routesThrough(station)) {
                for (String next : r.stations()) {
                    if (seen.add(next)) {
                        queue.add(next);
                    }
                }
            }
        }
        return seen;
    }

    private static void relax(PriorityQueue<Node> queue, Map<State, Label> best,
                              Node next, Comparator<Label> cmp) {
        Label old = best.get(next.state());
        if (old == null || cmp.compare(next.label(), old) < 0) {
            best.put(next.state(), next.label());
            queue.add(next);
        }
    }

    /** 父指针链还原成一段段乘车记录。换乘那一跳站名没变，不算一段。 */
    private static Journey toJourney(Node end) {
        List<Leg> legs = new ArrayList<>();
        Node cur = end;
        while (cur.prev() != null) {
            if (!cur.state().station().equals(cur.prev().state().station())) {
                legs.add(new Leg(cur.state().route(),
                        cur.prev().state().station(),
                        cur.state().station()));
            }
            cur = cur.prev();
        }
        Collections.reverse(legs);
        return new Journey(List.copyOf(legs));
    }

    private record State(String station, Route route) {
    }

    private record Label(int transfers, int stops) {
    }

    private record Node(State state, Label label, Node prev) {
    }
}
