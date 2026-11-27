package com.wuhanbus.pro.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.wuhanbus.pro.algo.GraphBuilder;
import com.wuhanbus.pro.domain.Route;

class GraphHolderTest {

    @Test
    void 替换后旧快照仍完整() {
        GraphHolder holder = new GraphHolder();
        holder.replace(new GraphSnapshot(GraphBuilder.build(List.of()), 0));
        GraphSnapshot old = holder.current();

        var small = GraphBuilder.build(List.of(
                new Route("1", "1路", "甲站", "乙站", List.of("甲站", "乙站"))));
        holder.replace(new GraphSnapshot(small, 1));

        assertEquals(0, old.graph().stationCount());
        assertEquals(2, holder.current().graph().stationCount());
        assertEquals(1, holder.current().version());
    }
}
