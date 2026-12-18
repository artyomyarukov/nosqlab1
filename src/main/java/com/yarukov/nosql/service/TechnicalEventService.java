package com.yarukov.nosql.service;

import com.yarukov.nosql.dao.cassandra.TechnicalEventDao;
import com.yarukov.nosql.model.cassandra.TechnicalEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.datastax.oss.driver.api.core.DriverException;
import com.yarukov.nosql.dto.TechnicalEventPage;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TechnicalEventService {

    private static final int PAGE_SIZE = 10;
    private final TechnicalEventDao technicalEventDao;

    public void record(String objectType, String objectId, String eventType, String message) {
        TechnicalEvent event = newEvent(objectType, objectId, eventType, "INFO", message);

        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    save(event);
                }
            });
            return;
        }
        save(event);
    }

    public void recordError(String objectType, String objectId, String eventType, RuntimeException error) {
        save(newEvent(objectType, objectId, eventType, "ERROR", error.getClass().getSimpleName()));
    }

    private TechnicalEvent newEvent(String objectType, String objectId, String eventType, String level, String message) {
        Instant occurredAt = Instant.now();
        LocalDate weekStart = LocalDate.ofInstant(occurredAt, ZoneOffset.UTC)
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new TechnicalEvent(objectType, objectId, weekStart, occurredAt,
                UUID.randomUUID(), eventType, level, message);
    }

    private void save(TechnicalEvent event) {
        try {
            technicalEventDao.save(event);
        } catch (DataAccessException | DriverException error) {
            log.warn("Не удалось записать событие {} объекта {} {} в Cassandra",
                    event.eventType(), event.objectType(), event.objectId(), error);
        }
    }

    public TechnicalEventPage findByObject(String objectType, String objectId, LocalDate date, String cursor) {
        if (!java.util.Set.of("TICKET", "USER").contains(objectType)) {
            throw new IllegalArgumentException("objectType должен быть TICKET или USER");
        }
        return technicalEventDao.findLatest(objectType, objectId, week(date), PAGE_SIZE, cursor);
    }

    public TechnicalEventPage findByType(String eventType, LocalDate date, String cursor) {
        return technicalEventDao.findByType(eventType, week(date), PAGE_SIZE, cursor);
    }

    public TechnicalEventPage findByLevel(String level, LocalDate date, String cursor) {
        if (!java.util.Set.of("INFO", "WARN", "ERROR").contains(level)) {
            throw new IllegalArgumentException("level должен быть INFO, WARN или ERROR");
        }
        return technicalEventDao.findByLevel(level, week(date), PAGE_SIZE, cursor);
    }

    private LocalDate week(LocalDate date) {
        LocalDate selected = date == null ? LocalDate.now(ZoneOffset.UTC) : date;
        return selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
