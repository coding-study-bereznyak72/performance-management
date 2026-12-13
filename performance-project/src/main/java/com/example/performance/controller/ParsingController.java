package com.example.performance.controller;

import com.example.performance.service.ParsingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/parse")
public class ParsingController {

    private final ParsingService parsingService;

    public ParsingController(ParsingService parsingService) {
        this.parsingService = parsingService;
    }

    @PostMapping("/batch")
    public ResponseEntity<Map<String, Object>> parseBatch(
            @RequestParam(defaultValue = "1000") int count,
            @RequestParam(defaultValue = "true") boolean parallel) {
        Map<String, Object> result = parsingService.parseBatch(count, parallel);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> stats() {
        return ResponseEntity.ok(parsingService.getStats());
    }

    @DeleteMapping("/cache")
    public ResponseEntity<String> clearCache() {
        parsingService.clearCache();
        return ResponseEntity.ok("Cache cleared");
    }

    @GetMapping("/health-check")
    public ResponseEntity<String> health() {
        return ResponseEntity.ok("Parser service is running");
    }
}
