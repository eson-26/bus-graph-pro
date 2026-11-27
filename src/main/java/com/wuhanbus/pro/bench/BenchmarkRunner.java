package com.wuhanbus.pro.bench;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * 简单 HTTP 压测：先预热 100 次，再按并发发请求，输出 JSON。
 *
 * <pre>
 *   scripts/bench.sh 2000 32
 * </pre>
 */
public final class BenchmarkRunner {

    private BenchmarkRunner() {
    }

    public static void main(String[] args) throws Exception {
        Map<String, String> opts = parse(args);
        int requests = Integer.parseInt(opts.getOrDefault("requests", "2000"));
        int concurrency = Integer.parseInt(opts.getOrDefault("concurrency", "32"));
        String baseUrl = opts.getOrDefault("url", "http://localhost:18080/api/v1/journeys");
        String from = opts.getOrDefault("from", "汉口火车站");
        String to = opts.getOrDefault("to", "武昌火车站综合体站");
        String url = baseUrl + "?from=" + enc(from) + "&to=" + enc(to);

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        for (int i = 0; i < 100; i++) {
            send(client, url);
        }

        ExecutorService pool = Executors.newFixedThreadPool(concurrency);
        long start = System.nanoTime();
        List<Future<Long>> futures = new ArrayList<>(requests);
        for (int i = 0; i < requests; i++) {
            futures.add(pool.submit(() -> send(client, url)));
        }

        long[] samples = new long[requests];
        int errors = 0;
        for (int i = 0; i < requests; i++) {
            try {
                long nanos = futures.get(i).get();
                if (nanos < 0) {
                    errors++;
                } else {
                    samples[i] = nanos;
                }
            } catch (ExecutionException e) {
                errors++;
            }
        }
        long elapsedNanos = System.nanoTime() - start;

        pool.shutdown();
        pool.awaitTermination(10, TimeUnit.SECONDS);

        long[] valid = Arrays.stream(samples).filter(v -> v > 0).toArray();
        double qps = requests / (elapsedNanos / 1_000_000_000.0);

        System.out.printf(
                "{\"requests\":%d,\"concurrency\":%d,\"qps\":%.1f,"
                        + "\"p50Ms\":%.2f,\"p95Ms\":%.2f,\"p99Ms\":%.2f,\"errors\":%d}%n",
                requests, concurrency, qps,
                Percentiles.of(valid, 50) / 1_000_000.0,
                Percentiles.of(valid, 95) / 1_000_000.0,
                Percentiles.of(valid, 99) / 1_000_000.0,
                errors);
    }

    private static long send(HttpClient client, String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            long start = System.nanoTime();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            long nanos = System.nanoTime() - start;
            return response.statusCode() == 200 ? nanos : -1;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return -1;
        } catch (Exception e) {
            return -1;
        }
    }

    private static String enc(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> opts = new HashMap<>();
        for (String arg : args) {
            if (arg.startsWith("--") && arg.contains("=")) {
                int eq = arg.indexOf('=');
                opts.put(arg.substring(2, eq), arg.substring(eq + 1));
            }
        }
        return opts;
    }
}
