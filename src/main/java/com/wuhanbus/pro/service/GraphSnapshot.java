package com.wuhanbus.pro.service;

import java.util.List;

import com.wuhanbus.pro.algo.Graph;
import com.wuhanbus.pro.algo.GraphBuilder;

/** 某一版图和它的版本号。查询要么拿到旧快照，要么拿到新快照。 */
public record GraphSnapshot(Graph graph, int version) {

    public static GraphSnapshot empty() {
        return new GraphSnapshot(GraphBuilder.build(List.of()), 0);
    }
}
