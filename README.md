# Pickwalk

A small warehouse simulator in Kotlin. Pickers walk through the aisles to fetch customer orders. The program plays whole days with different ways of organising the pickers, on exactly the same orders, and measures the orders ready on time, the distance walked and the time an order takes.

The simulation engine is written here, in under forty lines, without a simulation library. The project has no runtime dependency beyond the Kotlin standard library.

## Result

```
30 simulated days (seeds 1 to 30), 4 pickers
Every setting is an assumption (see Assumptions.kt), not data from a real warehouse.

Average day             ready on time   walked per order   arrival to ready   pickers busy
One order at a time             90.1%            117.5 m            6.6 min          72.1%
Up to 4 orders a trip          100.0%            103.0 m            4.2 min          66.6%
One zone per picker             35.7%            134.5 m           42.2 min          85.5%

Up to 4 orders a trip, against one order at a time on the same day
  ready on time     +9.8 points on average (from +0.7 to +22.4), better on 30 days of 30
  walked per order  -14.6 m on average (from -17.3 to -11.9), shorter on 30 days of 30

One zone per picker, against one order at a time on the same day
  ready on time     -54.5 points on average (from -69.3 to -39.3), better on 0 days of 30
  walked per order  +16.9 m on average (from +15.4 to +18.5), shorter on 0 days of 30
```

**Picking several orders together wins on each of the 30 days.** The gain comes when it is needed: in quiet hours a picker leaves with a single order, and trips fill up only once a queue forms. The 100.0% is rounded: a few orders are still late over the 30 days.

**Giving each picker a zone loses on each of them.** An order needs about two zones, so two people handle it one after the other, and each carries the box and walks back. It also has to wait for the picker of its zone, even when another one is free.

This does not mean zones are a bad idea in real warehouses. Here there is no conveyor between zones, pickers handle one box at a time, and nobody ever blocks an aisle, which is one of the problems zones are meant to avoid.

## Run it

You need a JDK 21.

```
./gradlew --quiet run             # compare the methods over 30 days
./gradlew --quiet run --args="1"  # one day in detail, here seed 1
./gradlew test
```

On Windows, use `.\gradlew` instead of `./gradlew`.

## How it works

1. `generateOrders` invents a day's orders from a seed, before anything is simulated. Every method then receives the same list.
2. `Simulation` keeps a list of future events sorted by time. It takes the next one, moves the clock to it, and handles it. Two events at the same instant are handled in the order they were scheduled.
3. `WarehouseDay` reacts to two events: an order arrives, a picker returns. After each one, a free picker takes the oldest waiting orders, one or several depending on the method. `ZonedDay` does the same with one queue per zone, and boxes that move from zone to zone.
4. `Warehouse` computes the walk: the shortest way between two stops, by the front or the back corridor, visiting the aisles in an S-shape.
5. `DayReport` turns a day into figures, and `Comparison` puts the methods side by side, day by day.

The same seed gives the same figures, to the last digit. Tests fix those of seed 1.

## Assumptions

All settings are in [`Assumptions.kt`](src/main/kotlin/warehouse/Assumptions.kt). They are plausible values chosen for this project, **not measurements from a real warehouse or company**.

| | |
|---|---|
| Building | 12 aisles, 3 m apart, 30 positions each, 1 m apart |
| Pickers | 4, walking at 1.25 m/s |
| Work | 10 s per item, 30 s per order, even when orders are picked together |
| Cart | 4 orders at most, when picking together |
| Zones | 3 aisles per picker, boxes carried by hand from one zone to the next |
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

- An animated view of a day in the browser.
- What happens when more orders come in than the pickers can handle.

## Authorship

This project was imagined and directed by Jalal Azouzout, and coded with Claude Code.
