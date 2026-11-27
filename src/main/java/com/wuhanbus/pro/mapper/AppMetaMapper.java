package com.wuhanbus.pro.mapper;

import org.apache.ibatis.annotations.Param;

public interface AppMetaMapper {

    String get(@Param("key") String key);

    void put(@Param("key") String key, @Param("value") String value);
}
