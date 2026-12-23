# Pickwalk

A small warehouse simulator in Kotlin. Pickers walk through the aisles to fetch customer orders; the program plays one day and measures the distance walked, the orders ready on time and the time orders spend waiting for a picker.

The simulation engine is written here, in under forty lines, without a simulation library. The project has no runtime dependency beyond the Kotlin standard library.

> Work in progress. Today it simulates one day with one way of working. Comparing several ways is the next step and does not exist yet.

## Run it

You need a JDK 21.

```
./gradlew --quiet run             # seed 1
./gradlew --quiet run --args="42" # another day
./gradlew test
```

On Windows, use `.\gradlew` instead of `./gradlew`.

```
One simulated day, seed 1, 4 pickers, one order at a time
Every setting is an assumption (see Assumptions.kt), not data from a real warehouse.

Orders            540 (1646 items)
Ready on time     532 of 540 (98.5%), promised within 15m
Distance walked   63.6 km, 117 m per order
Wait for a picker 3 min 25 s on average, 12 min 27 s at worst
Pickers busy      72.4% of the time
Last order ready  16:01

Orders by hour of arrival
  hour    orders   on time   average wait
  08:00       40    100.0%     0 min 04 s
  09:00       60    100.0%     0 min 12 s
  10:00       80    100.0%     1 min 04 s
  11:00      110    100.0%     6 min 21 s
  12:00       90     91.1%     9 min 49 s
  13:00       60    100.0%     1 min 54 s
  14:00       60    100.0%     0 min 40 s
  15:00       40    100.0%     0 min 10 s
```

The late orders arrive after the 11:00 peak, not during it: by noon the pickers are still working through the queue.

One day proves little. With seed 42, the same number of orders gives 86.9% on time instead of 98.5%. This is why the comparison to come will use many seeds.

## How it works

1. `generateOrders` invents the day's orders from a seed, before anything is simulated.
2. `Simulation` keeps a list of future events sorted by time. It takes the next one, moves the clock to it, and handles it. Two events at the same instant are handled in the order they were scheduled.
3. `WarehouseDay` reacts to two events: an order arrives, a picker returns. After each one, a free picker takes the oldest waiting order.
4. `Warehouse` computes the walk: the shortest way between two stops, by the front or the back corridor, visiting the aisles in an S-shape.
5. `DayReport` turns the result into figures.

The same seed gives the same figures, to the last digit. One test fixes those of seed 1.

## Assumptions

All settings are in [`Assumptions.kt`](src/main/kotlin/warehouse/Assumptions.kt). They are plausible values chosen for this project, **not measurements from a real warehouse or company**.

| | |
|---|---|
| Building | 12 aisles, 3 m apart, 30 positions each, 1 m apart |
| Pickers | 4, walking at 1.25 m/s |
| Work | 10 s per item, 30 s per order |
| Orders | 540 a day, with a peak at 11:00, 1 to 5 items each |
| Promise | ready within 15 minutes of arriving |

The values were set so that the busy hours put the pickers under pressure. The percentages describe this invented warehouse, nothing else.

## What the model leaves out

- Pickers never get in each other's way, take no breaks and all work at the same speed.
- Nothing is ever out of stock.
- Every product is equally popular. In a real shop, a few products make up most of the orders.
- The number of orders in each hour is fixed; only their moments and contents change with the seed.
- The S-shape route is a simple rule, not the shortest possible route.

## Next

- Two other ways of working, compared on the same orders over many seeds.
- An animated view in the browser, and what happens when more orders come in than the pickers can handle.

## Authorship

This project was imagined and directed by Jalal Azouzout, and coded with Claude Code.
