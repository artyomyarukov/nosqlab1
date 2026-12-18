package com.yarukov.nosql.dto;

import com.yarukov.nosql.model.cassandra.TechnicalEvent;

import java.time.LocalDate;
import java.util.List;

public record TechnicalEventPage(LocalDate weekStart, List<TechnicalEvent> events, String nextCursor) {

}
