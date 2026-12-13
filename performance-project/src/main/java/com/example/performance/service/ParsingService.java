package com.example.performance.service;

import com.example.performance.model.ParsedRecord;
import com.example.performance.repository.ParsedRecordRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
public class ParsingService {

    private static final Logger log = LoggerFactory.getLogger(ParsingService.class);

    private final ParsedRecordRepository repository;
    private final MeterRegistry meterRegistry;
    private final Tracer tracer;

    private final Counter successCounter;
    private final Counter errorCounter;
    private final Counter dbSavedCounter;
    private final Timer parsingTimer;

    private final Map<String, Object> cache = Collections.synchronizedMap(new HashMap<>());

    private final ExecutorService executor = Executors.newFixedThreadPool(
            Runtime.getRuntime().availableProcessors());

    public ParsingService(ParsedRecordRepository repository, MeterRegistry meterRegistry, Tracer tracer) {
        this.repository = repository;
        this.meterRegistry = meterRegistry;
        this.tracer = tracer;

        this.successCounter = Counter.builder("parsing.success")
                .description("Number of successfully parsed records")
                .register(meterRegistry);
        this.errorCounter = Counter.builder("parsing.errors")
                .description("Number of failed parsing attempts")
                .register(meterRegistry);
        this.dbSavedCounter = Counter.builder("parsing.db.saved")
                .description("Number of records saved to database")
                .register(meterRegistry);
        this.parsingTimer = Timer.builder("parsing.duration")
                .description("Time taken to parse a batch")
                .register(meterRegistry);
    }

    @Transactional
    public Map<String, Object> parseBatch(int count, boolean useParallel) {
        Span span = tracer.spanBuilder("parseBatch").startSpan();
        try (var scope = span.makeCurrent()) {
            span.setAttribute("batch.size", count);
            span.setAttribute("parallel", useParallel);

            return parsingTimer.record(() -> doParse(count, useParallel));
        } finally {
            span.end();
        }
    }

    private Map<String, Object> doParse(int count, boolean useParallel) {
        long start = System.currentTimeMillis();
        List<String> sources = generateSources(count);

        List<ParsedRecord> records;
        if (useParallel) {
            records = parseParallel(sources);
        } else {
            records = parseSequential(sources);
        }

        repository.saveAll(records);
        dbSavedCounter.increment(records.size());

        long duration = System.currentTimeMillis() - start;

        Map<String, Object> result = new HashMap<>();
        result.put("processed", records.size());
        result.put("success", records.stream().filter(r -> "SUCCESS".equals(r.getStatus())).count());
        result.put("errors", records.stream().filter(r -> "ERROR".equals(r.getStatus())).count());
        result.put("durationMs", duration);
        result.put("mode", useParallel ? "parallel" : "sequential");
        return result;
    }

    private List<String> generateSources(int count) {
        return IntStream.range(0, count)
                .mapToObj(i -> "{\"id\":\"item-" + i + "\",\"value\":" + (i % 100) + ",\"text\":\"data-" + UUID.randomUUID() + "\"}")
                .collect(Collectors.toList());
    }

    private List<ParsedRecord> parseSequential(List<String> sources) {
        List<ParsedRecord> result = new ArrayList<>();
        for (String src : sources) {
            result.add(parseSingle(src));
        }
        return result;
    }

    private List<ParsedRecord> parseParallel(List<String> sources) {
        ConcurrentHashMap<Integer, ParsedRecord> map = new ConcurrentHashMap<>();
        List<Future<?>> futures = new ArrayList<>();

        for (int i = 0; i < sources.size(); i++) {
            final int idx = i;
            final String src = sources.get(i);
            futures.add(executor.submit(() -> {
                ParsedRecord rec = parseSingle(src);
                map.put(idx, rec);
            }));
        }

        for (Future<?> f : futures) {
            try {
                f.get(5, TimeUnit.SECONDS);
            } catch (Exception e) {
                log.error("Task failed", e);
                errorCounter.increment();
            }
        }

        return new ArrayList<>(map.values());
    }

    private ParsedRecord parseSingle(String json) {
        Span span = tracer.spanBuilder("parseSingle").startSpan();
        try (var scope = span.makeCurrent()) {
            long start = System.nanoTime();
            ParsedRecord record = new ParsedRecord();
            record.setSourceId(extractId(json));
            record.setContent(json);

            if (Math.random() < 0.05) {
                record.setStatus("ERROR");
                errorCounter.increment();
                span.setAttribute("status", "error");
            } else {
                simulateWork();
                record.setStatus("SUCCESS");
                successCounter.increment();
                span.setAttribute("status", "success");
            }
            record.setProcessingTimeMs((System.nanoTime() - start) / 1_000_000);
            return record;
        } finally {
            span.end();
        }
    }

    private String extractId(String json) {
        int start = json.indexOf("\"id\":\"") + 6;
        int end = json.indexOf("\"", start);
        return start > 6 && end > start ? json.substring(start, end) : "unknown";
    }

    private void simulateWork() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 100; i++) {
            sb.append(Math.sin(i));
        }
        cache.put(UUID.randomUUID().toString(), sb.toString());
    }

    public Map<String, Object> getStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalRecords", repository.count());
        stats.put("successCount", repository.countByStatus("SUCCESS"));
        stats.put("errorCount", repository.countByStatus("ERROR"));
        stats.put("cacheSize", cache.size());
        return stats;
    }

    public void clearCache() {
        cache.clear();
    }
}
