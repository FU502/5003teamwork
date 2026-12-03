"""Generate transactional MySQL inserts for a fresh development or benchmark DB."""

import argparse
import random
from collections import defaultdict
from datetime import datetime, timedelta
from pathlib import Path


# Public fixture for the demo password Demo5003!; never load into a live database.
DEMO_PASSWORD_HASH = "$2b$12$vNc4jJ0Rg.s27r7xv/UCOe7V2ArWfCnTR7uflImJLg4FUHW3peFoS"
BATCH_SIZE = 500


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


def write_seed(stream, order_count, seed):
    rng = random.Random(seed)
    user_count = max(25, order_count // 25)
    branch_names = {2: "Demo North", 3: "Demo South"}
    warehouses = [(1, "Demo Hub", 1, None), (2, branch_names[2], 2, 1),
                  (3, branch_names[3], 2, 1)]
    riders = [(i, f"19001{i:06d}", f"Demo Rider {i}", DEMO_PASSWORD_HASH,
               (2, 3)[(i - 1) % 2]) for i in range(1, 21)]
    users = [(i, f"19000{i:06d}", f"Demo User {i}", DEMO_PASSWORD_HASH)
             for i in range(1, user_count + 1)]
    epoch = datetime(2026, 1, 1)

    stream.write("START TRANSACTION;\n")
    insert(stream, "warehouse", "id, name, level, parent_id", warehouses)
    stream.write("UPDATE warehouse SET longitude = 114.10 + id * 0.01, "
                 "latitude = 22.30 + id * 0.01 WHERE id IN (1, 2, 3);\n")
    insert(stream, "app_user", "id, phone, nickname, password", users)
    insert(stream, "rider", "id, phone, name, password, position_id", riders)

    for start in range(1, order_count + 1, BATCH_SIZE):
        rows = defaultdict(list)
        for i in range(start, min(start + BATCH_SIZE, order_count + 1)):
            created = epoch + timedelta(minutes=i)
            user_id = rng.randint(1, user_count)
            logistics = i % 2 == 1
            business_type = "LOGISTICS" if logistics else "ERRAND"
            status = rng.choices(["PENDING", "DELIVERED", "CANCELLED"], [60, 35, 5])[0]
            updated = created if status == "PENDING" else created + timedelta(minutes=30)
            arrival = rng.choice((2, 3))
            origin = 5 - arrival
            if logistics:
                pickup, dropoff = branch_names[origin], branch_names[arrival]
                route = f"{origin}-1-{arrival}"
                current = arrival if status == "DELIVERED" else origin
                next_position = 1 if status == "PENDING" else None
                remaining = "" if status == "DELIVERED" else route
                weight = rng.randint(1, 50)
            else:
                pickup, dropoff = f"Demo shop {origin}", f"Demo building {i % 200 + 1}"
                route = current = next_position = remaining = weight = None
                rows["errands"].append((i, rng.choice(("BUY", "DELIVER", "PICKUP")),
                                        "Contact recipient on arrival"))
            rows["logs"].append((i, None, "PENDING", created))
            rider_id = None
            if status == "DELIVERED":
                rider_id = rng.randint(1, len(riders))
                rows["logs"].append((i, "PENDING", "ACCEPTED", created + timedelta(minutes=5)))
            if status != "PENDING":
                previous = "ACCEPTED" if status == "DELIVERED" else "PENDING"
                rows["logs"].append((i, previous, status, updated))
            rows["orders"].append((
                i, user_id, business_type, pickup, dropoff, weight, status, rider_id,
                rng.randint(10, 80), created, updated, route, remaining, current, next_position
            ))
            if logistics and status == "DELIVERED":
                dispatched = created + timedelta(minutes=5)
                rows["dispatches"].append((rider_id, str(i), origin, 1, "COMPLETED",
                                           dispatched, created + timedelta(minutes=15)))
                rows["dispatches"].append((rider_id, str(i), 1, arrival, "COMPLETED",
                                           created + timedelta(minutes=15), updated))
        insert(stream, "delivery_order",
               "id, user_id, business_type, pickup_address, delivery_address, weight_kg, status, "
               "rider_id, expected_fee, created_at, updated_at, route, nf_route, current_position, next_position",
               rows["orders"])
        insert(stream, "errand_order_detail", "order_id, errand_type, pickup_note", rows["errands"])
        insert(stream, "order_status_log", "order_id, old_status, new_status, changed_at", rows["logs"])
        insert(stream, "dispatch_record",
               "rider_id, orders, start_position, end_position, status, created_at, finish_time",
               rows["dispatches"])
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
