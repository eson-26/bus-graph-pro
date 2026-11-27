package com.wuhanbus.pro.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import com.wuhanbus.pro.algo.Preference;
import com.wuhanbus.pro.algo.QueryOptions;
import com.wuhanbus.pro.config.BatchProperties;
import com.wuhanbus.pro.support.ApiException;
import com.wuhanbus.pro.support.ErrorCode;
import com.wuhanbus.pro.support.TraceIdFilter;
import com.wuhanbus.pro.web.dto.BatchItemResponse;
import com.wuhanbus.pro.web.dto.ErrorResponse;
import com.wuhanbus.pro.web.dto.JourneyQuery;
import com.wuhanbus.pro.web.dto.JourneyResponse;
import com.wuhanbus.pro.web.dto.LegResponse;

import jakarta.annotation.PreDestroy;

/**
 * 批量查询：CPU 型的图算法用固定大小平台线程池（核数个），不是虚拟线程。
 * 单条失败只影响那一条，整批按输入顺序返回。
 */
@Service
public class BatchQueryService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(BatchQueryService.class);

    private final JourneyService journeyService;
    private final int maxSize;
    private final ExecutorService pool;

    public BatchQueryService(JourneyService journeyService, BatchProperties properties) {
        this.journeyService = journeyService;
        this.maxSize = properties.maxSize();

        int threads = properties.threads() > 0
                ? properties.threads()
                : Math.max(2, Runtime.getRuntime().availableProcessors());
        AtomicInteger counter = new AtomicInteger();
        ThreadFactory factory = runnable -> new Thread(runnable, "batch-query-" + counter.getAndIncrement());

        this.pool = new ThreadPoolExecutor(
                threads, threads,
                0L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(Math.max(1, maxSize)),
                factory,
                new ThreadPoolExecutor.CallerRunsPolicy());
    }

    public List<BatchItemResponse> queryAll(List<JourneyQuery> queries) {
        if (queries == null || queries.isEmpty()) {
            throw new ApiException(ErrorCode.INVALID_PARAM, "queries 不能为空");
        }
        if (queries.size() > maxSize) {
            throw new ApiException(ErrorCode.INVALID_PARAM, "一次最多查询 " + maxSize + " 条");
        }

        String traceId = MDC.get(TraceIdFilter.MDC_KEY);
        List<Callable<BatchItemResponse>> tasks = new ArrayList<>(queries.size());
        for (int i = 0; i < queries.size(); i++) {
            int index = i;
            JourneyQuery query = queries.get(i);
            tasks.add(() -> executeOne(index, query, traceId));
        }

        try {
            List<Future<BatchItemResponse>> futures = pool.invokeAll(tasks);
            List<BatchItemResponse> results = new ArrayList<>(futures.size());
            for (Future<BatchItemResponse> future : futures) {
                results.add(future.get());
            }
            return results;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "批量查询被中断");
        } catch (ExecutionException e) {
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "批量查询失败");
        }
    }

    private BatchItemResponse executeOne(int index, JourneyQuery query, String traceId) {
        try {
            Preference preference = query.preference() == null ? Preference.TRANSFERS : query.preference();
            QueryOptions options = new QueryOptions(query.maxTransfers(), query.maxStops(), preference);
            JourneyResult result = journeyService.query(query.from(), query.to(), options);
            return new BatchItemResponse(index, "OK", toResponse(result), null);
        } catch (ApiException e) {
            return new BatchItemResponse(index, "ERROR", null,
                    new ErrorResponse(e.code().name(), e.getMessage(), e.details(), traceId));
        } catch (IllegalArgumentException e) {
            return new BatchItemResponse(index, "ERROR", null,
                    new ErrorResponse(ErrorCode.INVALID_PARAM.name(), e.getMessage(), Map.of(), traceId));
        } catch (Exception e) {
            log.error("批量查询单条失败 index={}", index, e);
            return new BatchItemResponse(index, "ERROR", null,
                    new ErrorResponse(ErrorCode.INTERNAL_ERROR.name(), "服务内部错误", Map.of(), traceId));
        }
    }

    private static JourneyResponse toResponse(JourneyResult result) {
        List<LegResponse> legs = result.legs().stream()
                .map(l -> new LegResponse(l.routeNo(), l.board(), l.alight(), l.stops()))
                .toList();
        return new JourneyResponse(result.from(), result.to(), result.transfers(),
                result.totalStops(), legs, result.graphVersion());
    }

    @PreDestroy
    @Override
    public void close() {
        pool.shutdown();
        try {
            if (!pool.awaitTermination(5, TimeUnit.SECONDS)) {
                pool.shutdownNow();
            }
        } catch (InterruptedException e) {
            pool.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
