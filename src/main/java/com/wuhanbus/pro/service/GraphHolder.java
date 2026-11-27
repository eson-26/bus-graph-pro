package com.wuhanbus.pro.service;

import java.util.concurrent.atomic.AtomicReference;

import org.springframework.stereotype.Component;

/** 用原子引用持有当前不可变图；重导入时整块替换，查询永远看到完整的一版。 */
@Component
public class GraphHolder {

    private final AtomicReference<GraphSnapshot> current = new AtomicReference<>(GraphSnapshot.empty());

    public GraphSnapshot current() {
        return current.get();
    }

    public void replace(GraphSnapshot snapshot) {
        current.set(snapshot);
    }
}
