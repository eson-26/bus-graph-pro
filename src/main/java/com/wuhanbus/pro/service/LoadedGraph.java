package com.wuhanbus.pro.service;

import com.wuhanbus.pro.algo.Graph;

/** 从 MySQL 读出来的一版图和版本号。 */
public record LoadedGraph(Graph graph, int version) {
}
