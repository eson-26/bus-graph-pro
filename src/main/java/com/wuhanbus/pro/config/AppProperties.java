package com.wuhanbus.pro.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AppProperties {

    private final String dataPath;
    private final boolean importAuto;
    private final String adminToken;

    public AppProperties(
            @Value("${app.data-path:data/wuhan_bus.xlsx}") String dataPath,
            @Value("${app.import.auto:true}") boolean importAuto,
            @Value("${app.admin.token:}") String adminToken) {
        this.dataPath = dataPath;
        this.importAuto = importAuto;
        this.adminToken = adminToken;
    }

    public static AppProperties of(String dataPath, boolean importAuto, String adminToken) {
        return new AppProperties(dataPath, importAuto, adminToken);
    }

    public String dataPath() {
        return dataPath;
    }

    public boolean importAuto() {
        return importAuto;
    }

    public String adminToken() {
        return adminToken;
    }
}
