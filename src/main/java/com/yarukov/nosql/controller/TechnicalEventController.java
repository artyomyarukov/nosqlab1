package com.yarukov.nosql.controller;

import com.yarukov.nosql.dto.TechnicalEventPage;
import com.yarukov.nosql.service.TechnicalEventService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
public class TechnicalEventController {

    private final TechnicalEventService eventService;

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidRequest(IllegalArgumentException error) {
        return Map.of("message", error.getMessage());
    }

    @GetMapping("/by-object")
    public TechnicalEventPage byObject(
            @RequestParam String objectType, @RequestParam String objectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestParam(required = false) String cursor) {
        return eventService.findByObject(objectType, objectId, weekStart, cursor);
    }

    @GetMapping("/by-type")
    public TechnicalEventPage byType(
            @RequestParam String eventType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestParam(required = false) String cursor) {
        return eventService.findByType(eventType, weekStart, cursor);
    }

    @GetMapping("/by-level")
    public TechnicalEventPage byLevel(
            @RequestParam String level,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart,
            @RequestParam(required = false) String cursor) {
        return eventService.findByLevel(level, weekStart, cursor);
    }
}
