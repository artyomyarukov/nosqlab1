CREATE TABLE IF NOT EXISTS food_delivery.events_by_object (
    object_type text,
    object_id text,
    week_start date,
    occurred_at timestamp,
    event_id uuid,
    event_type text,
    level text,
    message text,
    PRIMARY KEY ((object_type, object_id, week_start), occurred_at, event_id)
) WITH CLUSTERING ORDER BY (occurred_at DESC, event_id DESC);

CREATE TABLE IF NOT EXISTS food_delivery.events_by_type (
    event_type text,
    week_start date,
    occurred_at timestamp,
    event_id uuid,
    object_type text,
    object_id text,
    level text,
    message text,
    PRIMARY KEY ((event_type, week_start), occurred_at, event_id)
) WITH CLUSTERING ORDER BY (occurred_at DESC, event_id DESC);

CREATE TABLE IF NOT EXISTS food_delivery.events_by_level (
    level text,
    week_start date,
    occurred_at timestamp,
    event_id uuid,
    object_type text,
    object_id text,
    event_type text,
    message text,
    PRIMARY KEY ((level, week_start), occurred_at, event_id)
) WITH CLUSTERING ORDER BY (occurred_at DESC, event_id DESC);
