# Pickwalk

A small warehouse simulator in Kotlin. Pickers walk through the aisles to fetch customer orders. The program plays whole days with different ways of organising the pickers, on exactly the same orders, and measures the orders ready on time, the distance walked and the time an order takes.

![Three warehouses seen from above. Late orders pile up in red in the third one.](docs/view.png)

The simulation engine is written here, in two short files, without a simulation library. The simulator needs nothing beyond the Kotlin standard library. The same code runs on Java, for the terminal, and inside the browser, for the 3D page, which draws with Three.js.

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

### Where should the best sellers go?

Above, every product sells equally well. In a real shop, a few make most of the sales. Here a fifth of the products make about four fifths of them, and four ways of storing them are compared on the same 30 days. Each storage is chosen by looking at 20 other days, never at the days it is judged on.

```
Best sellers                One order at a time  Up to 4 orders a trip    One zone per picker
Scattered                        92.7%  116.4 m        100.0%  102.1 m         35.4%  136.1 m
Near the station                100.0%   57.2 m        100.0%   55.2 m         18.8%   64.0 m
Front of every aisle            100.0%   69.3 m        100.0%   65.2 m         70.8%   74.7 m
Improved by the program         100.0%   56.9 m        100.0%   54.9 m         23.8%   63.4 m
```

**Storing best sellers near the station halves the walk, unless each picker has a zone.** Then nearly all the work falls on the first picker, and fewer orders are on time than with products scattered at random. With best sellers at the front of every aisle, the walk is a little longer but the work is shared, and zones go from 35% to 71% on time. The best storage depends on how the pickers are organised.

**A program that improves the storage by itself barely beats the simple rule.** It starts from scattered products, swaps two of them, walks the past orders again, and undoes the swap if they got longer, 100,000 times. Nobody tells it that best sellers belong near the station, and it finds that out. On the past orders it saves 1.6 m per order over the rule, but on new days only 0.3 m, and it is shorter on 24 days of 30. Most of what it seemed to gain was learning the past by heart. It only looks at the distance of orders picked one at a time, so it does not help zones either.

## Run it

You need a JDK 21.

```
./gradlew --quiet runJvm                  # compare the methods over 30 days
./gradlew --quiet runJvm --args="1"       # one day in detail, here seed 1
./gradlew --quiet runJvm --args="aisles"  # compare again with other rules in the aisles
./gradlew --quiet runJvm --args="storage" # compare ways of storing the best sellers
./gradlew --quiet view                    # the 3D view, at http://localhost:8000
./gradlew allTests                        # tests of the simulator, on Java and on WebAssembly
./gradlew page                            # the page and the simulator together, in build/page
node --test "web/*.test.js"               # tests of the page, after the line above; needs Node 22
```

On Windows, use `.\gradlew` instead of `./gradlew`.

## The 3D view

The three methods play the same day side by side, ten times faster than real time. Orders waiting for a picker pile up at the front, and turn red once they are late. Click a warehouse to get closer, then a picker to see the order, the route and the shelves still to visit. Drag the bar at the bottom to move through the day.

The gear opens the settings: the rules of the aisles, the number of pickers, the boxes per trip, the number of orders, where the best sellers are stored, and another day. After each change the simulator plays the whole day again with the three methods, and the page shows it from the same moment.

The heat map shows how many items are taken at each position in the day. With "Improved", the products can be seen moving while the program looks for a better storage.

The page decides nothing. The simulator, compiled to WebAssembly, runs beside it and gives back where each picker is and when; the page only draws that. The tests of the simulator run on both sides, so the figures of the page are those of the terminal. It needs a browser with WebAssembly garbage collection, which recent versions of Chrome, Edge, Firefox and Safari have.

It starts with seed 22, the day closest to the average of the 30 for one order at a time.

Pickers may be drawn on top of each other. In a wide aisle they are free to cross, and people are drawn larger than life to be seen from above.

## How it works

1. `generateBaskets` invents what customers ask for in a day from a seed, before anything is simulated. `Storage` says where each product is kept, which turns this into orders. Every method then receives the same list.
2. `Simulation` keeps a list of future events sorted by time. It takes the next one, moves the clock to it, and does what it says. Two events at the same instant are handled in the order they were scheduled. The sorted list is `PriorityQueue`, a binary heap.
3. `WarehouseDay` reacts to two events: an order arrives, a picker returns. After each one, a free picker takes the oldest waiting orders, one or several depending on the method. `ZonedDay` does the same with one queue per zone, and boxes that move from zone to zone.
4. `Warehouse` knows the floor: the shortest way between two stops, by the front or the back corridor, and the S-shaped order in which to visit the aisles. `Plan` lists what a picker sets out to do.
5. `Traffic` lets the pickers follow their plans under the rules of `AisleRules`, one aisle at a time, and `Walk` records where each of them is and when.
6. `DayReport` turns a day into figures, and `Comparison` puts the methods side by side, day by day. `StorageSearch` is the program that swaps products.
7. `DayJson` describes a day for the page in `web/`, and `Engine` is the function the page calls. There, `playback.js` finds what is happening at a given moment, and the other files draw it.

The same seed gives the same figures, to the last digit, on Java and in the browser. `SeededRandom` follows the published algorithm of `java.util.Random` for that. Tests fix the figures of seed 1.

## Assumptions

All settings are in [`Assumptions.kt`](src/commonMain/kotlin/warehouse/Assumptions.kt). They are plausible values chosen for this project, **not measurements from a real warehouse or company**.

| | |
|---|---|
| Building | 12 aisles, 3 m apart, 30 positions each, 1 m apart |
| Aisles | wide, both ways, no limit, unless another rule is chosen; pickers 2 m apart where nobody can pass |
| Pickers | 4, walking at 1.25 m/s |
| Work | 10 s per item, 30 s per order, even when orders are picked together |
| Cart | 4 orders at most, when picking together |
| Zones | 3 aisles per picker, boxes carried by hand from one zone to the next |
| Orders | 540 a day, with a peak at 11:00, 1 to 5 items each |
| Demand | every product sells equally well, unless best sellers are chosen; then the same favourites every day |
| Promise | ready within 15 minutes of arriving |

The values were set so that the busy hours put the pickers under pressure. The percentages describe this invented warehouse, nothing else.

## What the model leaves out

- Pickers take no breaks and all work at the same speed.
- The two corridors and the packing station are never crowded, whatever the rules.
- Pickers follow their route even when the next aisle is busy. A person might fetch another item first.
- Nothing is ever out of stock.
- Best sellers stay the same all year, and no two products are bought together more often than others.
- Moving products to a better place takes no time.
- The number of orders in each hour is fixed; only their moments and contents change with the seed.
- The S-shape route is a simple rule, not the shortest possible route.

## Next

- What happens when more orders come in than the pickers can handle.

## Authorship

This project was imagined and directed by Jalal Azouzout, and coded with Claude Code.
