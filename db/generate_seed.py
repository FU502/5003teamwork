"""Generate deterministic fixtures for an empty database with the workflow triggers installed."""

import argparse
import random
from datetime import datetime, timedelta
from pathlib import Path


DEMO_PASSWORD_HASH = "$2b$12$vNc4jJ0Rg.s27r7xv/UCOe7V2ArWfCnTR7uflImJLg4FUHW3peFoS"
BATCH_SIZE = 500
STATIONS = {
    1: ("Demo Hub", "114.11", "22.31"),
    2: ("Demo North", "114.12", "22.32"),
    3: ("Demo South", "114.13", "22.33"),
}
ORDER_COLUMNS = (
    "id, user_id, business_type, pickup_address, delivery_address, "
    "pickup_real_address, delivery_real_address, pickup_longitude, pickup_latitude, "
    "delivery_longitude, delivery_latitude, pickup_warehouse_id, delivery_warehouse_id, "
    "weight_kg, status, expected_fee, created_at, updated_at, route, nf_route, "
    "current_position, next_position, errand_type, verify_code"
)


def sql_value(value):
    if value is None:
        return "NULL"
    if isinstance(value, int):
        return str(value)
    return "'" + str(value).replace("'", "''") + "'"


def insert(stream, table, columns, rows):
    for start in range(0, len(rows), BATCH_SIZE):
        values = (
            "(" + ", ".join(map(sql_value, row)) + ")"
            for row in rows[start:start + BATCH_SIZE]
        )
        stream.write(f"INSERT INTO {table} ({columns}) VALUES\n")
        stream.write(",\n".join(values) + ";\n")


def advance(stream, ids, steps):
    if not ids:
        return
    joined = ",".join(map(str, ids))
    for assignment in steps:
        stream.write(f"UPDATE delivery_order SET {assignment} WHERE id IN ({joined});\n")


def accounts(stream, user_count):
    insert(stream, "warehouse", "id, name, longitude, latitude, level, parent_id",
           [(i, *station, 1 if i == 1 else 2, None if i == 1 else 1)
            for i, station in STATIONS.items()])
    insert(stream, "app_user", "id, phone, nickname, password",
           [(i, f"19000{i:06d}", f"Demo User {i}", DEMO_PASSWORD_HASH)
            for i in range(1, user_count + 1)])
    insert(stream, "rider", "id, phone, name, password, position_id",
           [(i, f"19001{i:06d}", f"Demo Rider {i}", DEMO_PASSWORD_HASH, (2, 3, 1)[(i - 1) % 3])
            for i in range(1, 22)])
    insert(stream, "courier", "id, phone, name, password, station_id, current_longitude, current_latitude",
           [(i, f"19002{i:06d}", f"Demo Courier {i}", DEMO_PASSWORD_HASH, i, *STATIONS[i][1:])
            for i in STATIONS])


def write_seed(stream, order_count, seed):
    rng = random.Random(seed)
    user_count = max(25, order_count // 25)
    epoch = datetime(2026, 1, 1)
    stream.write("START TRANSACTION;\n")
    accounts(stream, user_count)

    for start in range(1, order_count + 1, BATCH_SIZE):
        orders, tasks, dispatches, delivered_logistics, delivered_errands = [], [], [], [], []
        for i in range(start, min(start + BATCH_SIZE, order_count + 1)):
            created = epoch + timedelta(minutes=i)
            user_id = rng.randint(1, user_count)
            origin = rng.choice((2, 3))
            arrival = 5 - origin
            pickup_name, pickup_longitude, pickup_latitude = STATIONS[origin]
            delivery_name, delivery_longitude, delivery_latitude = STATIONS[arrival]
            pickup = f"Demo pickup {i % 200 + 1}"
            dropoff = f"Demo delivery {i % 170 + 1}"
            complete = rng.random() < 0.35
            if i % 2 == 1:
                route = f"{origin}-1-{arrival}"
                weight = rng.randint(1, 50)
                unit_cost = 10 if weight <= 20 else 20 if weight <= 40 else 30
                orders.append((i, user_id, "0", pickup_name, delivery_name, pickup, dropoff,
                               pickup_longitude, pickup_latitude, delivery_longitude, delivery_latitude,
                               origin, arrival, weight, "WAITING_PICKUP_COURIER", 2 * unit_cost + 10,
                               created, created, route, route, origin, 1, None, None))
                if complete:
                    delivered_logistics.append(i)
                    time = [created + timedelta(minutes=offset) for offset in (1, 5, 10, 15, 20, 25)]
                    tasks.extend([(origin, i, "PICKUP_FROM_HOME", pickup, pickup_name, "COMPLETED", time[0], time[1]),
                                  (arrival, i, "DELIVER_TO_HOME", delivery_name, dropoff, "COMPLETED", time[4], time[5])])
                    dispatches.extend([(origin - 1, str(i), origin, 1, "COMPLETED", time[1], time[2]),
                                       (3, str(i), 1, arrival, "COMPLETED", time[2], time[3])])
            else:
                orders.append((i, user_id, "1", pickup, dropoff, pickup, dropoff,
                               pickup_longitude, pickup_latitude, delivery_longitude, delivery_latitude,
                               None, None, None, "ERRAND_PENDING", None, created, created,
                               None, None, None, None, rng.choice(("buy", "send", "collect")),
                               f"{rng.randrange(10_000):04d}"))
                if complete:
                    delivered_errands.append(i)
        insert(stream, "delivery_order", ORDER_COLUMNS, orders)
        advance(stream, delivered_logistics, [
            "status = 'PICKING_UP'",
            "status = 'PENDING'",
            "status = 'ACCEPTED', rider_id = pickup_warehouse_id - 1",
            "status = 'PENDING', rider_id = NULL, current_position = 1, next_position = delivery_warehouse_id, "
            "nf_route = CONCAT('1-', delivery_warehouse_id)",
            "status = 'ACCEPTED', rider_id = 3",
            "status = 'WAITING_DELIVERY_COURIER', rider_id = NULL, "
            "current_position = delivery_warehouse_id, next_position = NULL, nf_route = ''",
            "status = 'DELIVERING'",
            "status = 'DELIVERED', updated_at = created_at + INTERVAL 25 MINUTE",
        ])
        advance(stream, delivered_errands, [
            "status = 'ERRAND_ACCEPTED', rider_id = MOD(id, 21) + 1",
            "status = 'ERRAND_IN_TRANSIT'",
            "status = 'DELIVERED', updated_at = created_at + INTERVAL 25 MINUTE",
        ])
        insert(stream, "courier_task",
               "courier_id, order_id, task_type, from_address, to_address, status, created_at, finish_time", tasks)
        insert(stream, "dispatch_record",
               "rider_id, orders, start_position, end_position, status, created_at, finish_time", dispatches)
    stream.write("COMMIT;\n")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--orders", type=int, default=500)
    parser.add_argument("--seed", type=int, default=5003)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.orders < 2:
        parser.error("--orders must be at least 2")
    with args.output.open("w", encoding="utf-8", newline="\n") as stream:
        write_seed(stream, args.orders, args.seed)


if __name__ == "__main__":
    main()
