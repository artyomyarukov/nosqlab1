import argparse
import csv
from datetime import date, datetime, time, timedelta, timezone
from pathlib import Path
from uuid import NAMESPACE_URL, uuid5


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--count", type=int, default=10_000)
    parser.add_argument("--week-start", type=date.fromisoformat)
    args = parser.parse_args()
    if args.count < 1:
        parser.error("--count must be positive")
    today = datetime.now(timezone.utc).date()
    week = args.week_start or today - timedelta(days=today.weekday())
    if week.weekday() != 0:
        parser.error("--week-start must be a Monday")

    output = Path(__file__).resolve().parents[1] / "build" / "bloom"
    output.mkdir(parents=True, exist_ok=True)
    columns = (
        "object_type", "object_id", "week_start", "occurred_at", "event_id",
        "event_type", "level", "message",
    )
    start = datetime.combine(week, time(), tzinfo=timezone.utc)
    with (output / "bloom-events.csv").open("w", newline="", encoding="utf-8") as file:
        writer = csv.writer(file)
        writer.writerow(columns)
        for index in range(1, args.count + 1):
            object_id = f"bloom-test-{index:05d}"
            occurred_at = start + timedelta(seconds=(index - 1) % (7 * 24 * 3600))
            event_id = uuid5(NAMESPACE_URL, f"bloom-experiment/{week}/{object_id}")
            writer.writerow((
                "TICKET", object_id, week.isoformat(),
                occurred_at.isoformat(timespec="milliseconds"), event_id,
                "BLOOM_TEST", "INFO", "Synthetic event for Bloom filter experiment",
            ))

    statements = [
        f"COPY food_delivery.{table} ({', '.join(columns)}) "
        "FROM '/tmp/bloom-events.csv' WITH HEADER = TRUE;"
        for table in ("events_by_object", "events_by_type", "events_by_level")
    ]
    (output / "bloom-load.cql").write_text("\n".join(statements) + "\n", encoding="utf-8")
    print(f"Generated {args.count} events for week {week}: {output}")
    print("Each event will be loaded into all three tables.")
    print("Existing IDs: bloom-test-00001 ... " + f"bloom-test-{args.count:05d}")
    print("Missing IDs for read tests: bloom-missing-00001, bloom-missing-00002, ...")
    print("Repeating with the same count and week overwrites the same primary keys.")


if __name__ == "__main__":
    main()
