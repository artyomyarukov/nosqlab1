package com.yarukov.nosql.model.cassandra;

import org.springframework.data.cassandra.core.cql.Ordering;
import org.springframework.data.cassandra.core.cql.PrimaryKeyType;
import org.springframework.data.cassandra.core.mapping.Column;
import org.springframework.data.cassandra.core.mapping.PrimaryKeyColumn;
import org.springframework.data.cassandra.core.mapping.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Table("events_by_object")
public record TechnicalEvent(
        @PrimaryKeyColumn(name = "object_type", ordinal = 0, type = PrimaryKeyType.PARTITIONED)
        String objectType,
        @PrimaryKeyColumn(name = "object_id", ordinal = 1, type = PrimaryKeyType.PARTITIONED)
        String objectId,
        @PrimaryKeyColumn(name = "week_start", ordinal = 2, type = PrimaryKeyType.PARTITIONED)
        LocalDate weekStart,
        @PrimaryKeyColumn(name = "occurred_at", ordinal = 3, ordering = Ordering.DESCENDING)
        Instant occurredAt,
        @PrimaryKeyColumn(name = "event_id", ordinal = 4, ordering = Ordering.DESCENDING)
        UUID eventId,
        @Column("event_type") String eventType,
        String level,
        String message
) {}
