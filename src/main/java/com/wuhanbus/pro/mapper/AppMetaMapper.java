package com.wuhanbus.pro.mapper;

import org.apache.ibatis.annotations.Param;

public interface AppMetaMapper {

    String get(@Param("key") String key);

    void put(@Param("key") String key, @Param("value") String value);

    /** 单条 SQL 自增，避免并发读-改-写丢版本。 */
    int increment(@Param("key") String key);
}
