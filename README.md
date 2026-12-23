# Pickwalk

A small warehouse simulator in Kotlin. Pickers walk through the aisles to fetch customer orders. The program plays whole days with different ways of organising the pickers, on exactly the same orders, and measures the orders ready on time, the distance walked and the time an order takes.

![Three warehouses seen from above. Late orders pile up in red in the third one.](docs/view.png)

The simulation engine is written here, in under forty lines, without a simulation library. The simulator needs nothing beyond the Kotlin standard library and the JDK; the 3D page uses Three.js.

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

This does not mean zones are a bad idea in real warehouses. Here there is no conveyor between zones, and pickers handle one box at a time.

### What if the aisles are narrow?

Above, aisles are wide: pickers pass and cross each other freely. The same 30 days can be played with stricter rules. In a narrow aisle nobody passes, so one picker stuck behind another waits. One-way aisles go up and down in turn. And the number of pickers at once in an aisle can be limited, the next one waiting at its entrance.

```
Orders ready on time, and minutes from arrival to ready

Aisles  Direction  At once      One order at a time  Up to 4 orders a trip    One zone per picker
wide    free       no limit        90.1%    6.6 min      100.0%    4.2 min       35.7%   42.2 min
wide    free       2               89.8%    6.7 min      100.0%    4.2 min       35.7%   42.2 min
any     free       1               75.8%    8.4 min      100.0%    4.6 min       35.7%   42.2 min
wide    one way    no limit        33.5%   33.1 min       96.9%    7.3 min       19.2%   96.7 min
wide    one way    2               33.3%   33.5 min       96.6%    7.3 min       19.2%   96.7 min
any     one way    1               30.0%   41.3 min       92.8%    8.1 min       18.9%   99.4 min
narrow  one way    no limit        33.2%   33.7 min       96.3%    7.4 min       19.2%   96.8 min
narrow  one way    2               33.1%   34.0 min       96.2%    7.4 min       19.2%   96.9 min
```

**Pickers rarely get in each other's way; one-way aisles are what costs.** With only four people in twelve aisles, not being able to pass changes almost nothing. But in a one-way aisle, a single item near the entrance means walking the whole aisle, and often another one to come back. Picking several orders together resists best, because the longer walk is shared.

Zones do not catch up. Their pickers are almost never held up, but congestion was not what made them slow.

## Run it

You need a JDK 21.

```
./gradlew --quiet run                  # compare the methods over 30 days
./gradlew --quiet run --args="1"       # one day in detail, here seed 1
./gradlew --quiet run --args="aisles"  # compare again with other rules in the aisles
./gradlew --quiet run --args="view"    # watch one day at http://localhost:8000
./gradlew test                         # tests of the simulator
node --test "web/*.test.js"            # tests of the page, needs Node 22
```

On Windows, use `.\gradlew` instead of `./gradlew`.

## The 3D view

The three methods play the same day side by side, ten times faster than real time. Orders waiting for a picker pile up at the front, and turn red once they are late. Click a warehouse to get closer, then a picker to see the order, the route and the shelves still to visit. Drag the bar at the bottom to move through the day.

The gear opens the rules of the aisles: wide or narrow, free or one way, how many people at once. The same day starts again from the same moment with the new rule.

The page decides nothing: it replays files written by the simulator, one for each set of rules, which record where each picker is and when. It shows seed 22, the day closest to the average of the 30 for one order at a time; `--args="view 7"` shows another one.

Pickers may be drawn on top of each other. In a wide aisle they are free to cross, and people are drawn larger than life to be seen from above.

## How it works

1. `generateOrders` invents a day's orders from a seed, before anything is simulated. Every method then receives the same list.
2. `Simulation` keeps a list of future events sorted by time. It takes the next one, moves the clock to it, and does what it says. Two events at the same instant are handled in the order they were scheduled.
3. `WarehouseDay` reacts to two events: an order arrives, a picker returns. After each one, a free picker takes the oldest waiting orders, one or several depending on the method. `ZonedDay` does the same with one queue per zone, and boxes that move from zone to zone.
4. `Warehouse` knows the floor: the shortest way between two stops, by the front or the back corridor, and the S-shaped order in which to visit the aisles. `Plan` lists what a picker sets out to do.
5. `Traffic` lets the pickers follow their plans under the rules of `AisleRules`, one aisle at a time, and `Walk` records where each of them is and when.
6. `DayReport` turns a day into figures, and `Comparison` puts the methods side by side, day by day.
7. `DayFile` writes a day for the page in `web/`. There, `playback.js` finds what is happening at a given moment, and the other files draw it.

The same seed gives the same figures, to the last digit. Tests fix those of seed 1.

## Assumptions

All settings are in [`Assumptions.kt`](src/main/kotlin/warehouse/Assumptions.kt). They are plausible values chosen for this project, **not measurements from a real warehouse or company**.

| | |
|---|---|
| Building | 12 aisles, 3 m apart, 30 positions each, 1 m apart |
| Aisles | wide, both ways, no limit, unless another rule is chosen; pickers 2 m apart where nobody can pass |
| Pickers | 4, walking at 1.25 m/s |
| Work | 10 s per item, 30 s per order, even when orders are picked together |
| Cart | 4 orders at most, when picking together |
| Zones | 3 aisles per picker, boxes carried by hand from one zone to the next |
| Orders | 540 a day, with a peak at 11:00, 1 to 5 items each |
| Promise | ready within 15 minutes of arriving |

The values were set so that the busy hours put the pickers under pressure. The percentages describe this invented warehouse, nothing else.

## What the model leaves out

- Pickers take no breaks and all work at the same speed.
- The two corridors and the packing station are never crowded, whatever the rules.
- Pickers follow their route even when the next aisle is busy. A person might fetch another item first.
- Nothing is ever out of stock.
- Every product is equally popular. In a real shop, a few products make up most of the orders.
- The number of orders in each hour is fixed; only their moments and contents change with the seed.
- The S-shape route is a simple rule, not the shortest possible route.

## Next

- What happens when more orders come in than the pickers can handle.

## Authorship

This project was imagined and directed by Jalal Azouzout, and coded with Claude Code.
