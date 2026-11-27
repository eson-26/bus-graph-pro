package com.wuhanbus.pro.service;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import com.wuhanbus.pro.algo.Journey;
import com.wuhanbus.pro.algo.QueryOptions;
import com.wuhanbus.pro.algo.TransferFinder;
import com.wuhanbus.pro.cache.CachedJourney;
import com.wuhanbus.pro.cache.JourneyCache;
import com.wuhanbus.pro.cache.JourneyKey;
import com.wuhanbus.pro.support.ApiException;
import com.wuhanbus.pro.support.ErrorCode;

/** 查询编排：校验 → 找图 → 算路 → 转成服务层结果。缓存会在下一任务接进来。 */
@Service
public class JourneyService {

    private final GraphHolder graphHolder;
    private final JourneyCache cache;

    public JourneyService(GraphHolder graphHolder, JourneyCache cache) {
        this.graphHolder = graphHolder;
        this.cache = cache;
    }

    public JourneyResult query(String from, String to, QueryOptions options) {
        GraphSnapshot snapshot = graphHolder.current();

        if (from == null || from.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_PARAM, "from 不能为空");
        }
        if (to == null || to.isBlank()) {
            throw new ApiException(ErrorCode.INVALID_PARAM, "to 不能为空");
        }
        if (from.equals(to)) {
            throw new ApiException(ErrorCode.SAME_STATION, "起点和终点是同一个站");
        }
        if (!snapshot.graph().hasStation(from)) {
            throw new ApiException(ErrorCode.STATION_NOT_FOUND, "没有这个站：" + from,
                    Map.of("station", from));
        }
        if (!snapshot.graph().hasStation(to)) {
            throw new ApiException(ErrorCode.STATION_NOT_FOUND, "没有这个站：" + to,
                    Map.of("station", to));
        }

        QueryOptions opts = options == null ? QueryOptions.defaults() : options;
        String key = JourneyKey.of(from, to, opts, snapshot.version());

        Optional<CachedJourney> cached = cache.get(key);
        if (cached.isPresent()) {
            CachedJourney value = cached.get();
            if (value.found()) {
                return value.journey();
            }
            throw noPath(from, snapshot);
        }

        TransferFinder finder = new TransferFinder(snapshot.graph());
        Optional<Journey> found = finder.find(from, to, opts);
        if (found.isEmpty()) {
            cache.put(key, CachedJourney.notFound());
            throw noPath(from, snapshot);
        }

        List<LegResult> legs = found.get().legs().stream()
                .map(l -> new LegResult(l.route().no(), l.board(), l.alight(), l.stops()))
                .toList();
        JourneyResult result = new JourneyResult(from, to, legs, snapshot.version());
        cache.put(key, CachedJourney.found(result));
        return result;
    }

    private static ApiException noPath(String from, GraphSnapshot snapshot) {
        TransferFinder finder = new TransferFinder(snapshot.graph());
        return new ApiException(ErrorCode.NO_PATH, "两站不在同一片公交网",
                Map.of("reachable", finder.reachableFrom(from).size(),
                        "total", snapshot.graph().stationCount()));
    }
}
