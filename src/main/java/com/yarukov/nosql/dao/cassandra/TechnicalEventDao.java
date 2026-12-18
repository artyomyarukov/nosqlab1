package com.yarukov.nosql.dao.cassandra;

import com.datastax.oss.driver.api.core.CqlSession;
import com.datastax.oss.driver.api.core.cql.BatchStatement;
import com.datastax.oss.driver.api.core.cql.BatchType;
import com.datastax.oss.driver.api.core.cql.PagingState;
import com.datastax.oss.driver.api.core.cql.ResultSet;
import com.datastax.oss.driver.api.core.cql.SimpleStatement;
import com.yarukov.nosql.dto.TechnicalEventPage;
import com.yarukov.nosql.model.cassandra.TechnicalEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.cassandra.core.CassandraTemplate;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
@Slf4j
public class TechnicalEventDao {

    private static final String SELECT_BY_WEEK = """
            SELECT * FROM events_by_object
            WHERE object_type = ? AND object_id = ? AND week_start = ?
            """;

    private final CassandraTemplate cassandraTemplate;
    private final CqlSession session;

    public void save(TechnicalEvent event) {
        var batch = BatchStatement.builder(BatchType.LOGGED);
        for (String table : List.of("events_by_object", "events_by_type", "events_by_level")) {
            var insert = session.prepare("INSERT INTO " + table + " "
                    + "(object_type, object_id, week_start, occurred_at, event_id, event_type, level, message) "
                    + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
            batch.addStatement(insert.bind(event.objectType(), event.objectId(), event.weekStart(),
                    event.occurredAt(), event.eventId(), event.eventType(), event.level(), event.message()));
        }
        ResultSet result = session.execute(batch.build().setIdempotent(true));
        var coordinator = result.getExecutionInfo().getCoordinator();
        if (coordinator != null) {
            log.info("Координатор записи событий Cassandra — {}", coordinator.getEndPoint());
        }
    }

    public TechnicalEventPage findLatest(String objectType, String objectId, LocalDate weekStart, int limit,
                                         String cursor) {
        return readPage(SimpleStatement.newInstance(SELECT_BY_WEEK, objectType, objectId, weekStart),
                weekStart, limit, cursor);
    }

    public TechnicalEventPage findByType(String eventType, LocalDate weekStart, int limit, String cursor) {
        return readPage(SimpleStatement.newInstance(
                "SELECT * FROM events_by_type WHERE event_type = ? AND week_start = ?", eventType, weekStart),
                weekStart, limit, cursor);
    }

    public TechnicalEventPage findByLevel(String level, LocalDate weekStart, int limit, String cursor) {
        return readPage(SimpleStatement.newInstance(
                "SELECT * FROM events_by_level WHERE level = ? AND week_start = ?", level, weekStart),
                weekStart, limit, cursor);
    }

    private TechnicalEventPage readPage(SimpleStatement statement, LocalDate weekStart, int limit, String cursor) {
        statement = statement.setPageSize(limit);
        if (cursor != null) {
            try {
                statement = statement.setPagingState(PagingState.fromString(cursor), session);
            } catch (IllegalArgumentException | IllegalStateException error) {
                throw new IllegalArgumentException("Некорректный курсор для выбранного объекта и недели", error);
            }
        }

        ResultSet result = session.execute(statement);
        var coordinator = result.getExecutionInfo().getCoordinator();
        if (coordinator != null) {
            log.info("Координатор чтения событий Cassandra — {}", coordinator.getEndPoint());
        }
        PagingState nextState = result.getExecutionInfo().getSafePagingState();
        int available = result.getAvailableWithoutFetching();
        List<TechnicalEvent> events = new ArrayList<>(available);
        for (int index = 0; index < available; index++) {
            events.add(cassandraTemplate.getConverter().read(TechnicalEvent.class, result.one()));
        }
        return new TechnicalEventPage(weekStart, events, nextState == null ? null : nextState.toString());
    }
}
