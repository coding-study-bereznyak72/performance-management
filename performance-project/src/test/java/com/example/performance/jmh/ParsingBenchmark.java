package com.example.performance.jmh;

import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
@Fork(1)
@Warmup(iterations = 2)
@Measurement(iterations = 3)
public class ParsingBenchmark {

    private List<String> data;

    @Setup
    public void setup() {
        data = IntStream.range(0, 10_000)
                .mapToObj(i -> "{\"id\":\"item-" + i + "\",\"value\":" + i + "}")
                .toList();
    }

    @Benchmark
    public void sequentialParse(Blackhole bh) {
        List<String> result = new ArrayList<>();
        for (String s : data) {
            result.add(parse(s));
        }
        bh.consume(result);
    }

    @Benchmark
    public void parallelStreamParse(Blackhole bh) {
        List<String> result = data.parallelStream()
                .map(this::parse)
                .toList();
        bh.consume(result);
    }

    private String parse(String json) {
        int hash = json.hashCode();
        for (int i = 0; i < 50; i++) {
            hash = hash * 31 + i;
        }
        return String.valueOf(hash);
    }
}
