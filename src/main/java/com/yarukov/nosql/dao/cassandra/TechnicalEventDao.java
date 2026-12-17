package com.yarukov.nosql.dao.cassandra;

import com.yarukov.nosql.model.cassandra.TechnicalEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.data.cassandra.core.CassandraTemplate;
import org.springframework.data.cassandra.core.query.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

import static org.springframework.data.cassandra.core.query.Criteria.where;

@Repository
@RequiredArgsConstructor
public class TechnicalEventDao {

    private final CassandraTemplate cassandraTemplate;

    public void save(TechnicalEvent event) {
        cassandraTemplate.insert(event);
    }

    public List<TechnicalEvent> findLatest(String objectType, String objectId, LocalDate weekStart, int limit) {
        Query query = Query.query(
                where("objectType").is(objectType),
                where("objectId").is(objectId),
                where("weekStart").is(weekStart)
        ).limit(limit);

        return cassandraTemplate.select(query, TechnicalEvent.class);
    }
}
