package com.wuhanbus.pro.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;

import com.wuhanbus.pro.data.RouteHeader;
import com.wuhanbus.pro.data.StationCountRow;

public interface StationMapper {

    List<StationCountRow> search(@Param("prefix") String prefix,
                                 @Param("contains") String contains,
                                 @Param("limit") int limit);

    List<RouteHeader> routesThrough(@Param("name") String name);
}
