package com.wuhanbus.pro.mapper;

import java.time.LocalDateTime;

import org.apache.ibatis.annotations.Param;

public interface ImportLogMapper {

    void insert(@Param("sourceFile") String sourceFile,
                @Param("importedAt") LocalDateTime importedAt,
                @Param("routeCount") int routeCount,
                @Param("stationCount") int stationCount,
                @Param("warnings") String warnings);

    int count();
}
