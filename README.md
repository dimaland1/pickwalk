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

### What if two pickers share a zone?

Four pickers then work in two zones of six aisles, instead of four zones of three. The same 30 days, with four pickers and with six:

```
4 pickers                 ready on time   walked per order   arrival to ready    trips per order
One zone per picker               35.7%            134.5 m           42.2 min               2.18
2 pickers per zone                48.4%            134.5 m           23.8 min               1.62
One order at a time               90.1%            117.5 m            6.6 min               1.00
Up to 4 orders a trip            100.0%            103.0 m            4.2 min               0.77

6 pickers                 ready on time   walked per order   arrival to ready    trips per order
One zone per picker               76.1%            134.7 m           10.9 min               2.43
2 pickers per zone                94.8%            134.4 m            5.6 min               1.97
One order at a time              100.0%            117.5 m            2.7 min               1.00
Up to 4 orders a trip            100.0%            114.6 m            2.8 min               0.95
```

**Two pickers per zone beat one, on each of the 30 days, but still lose to no zones at all.** They do not walk less. An order changes hands less often, and it waits for whichever of the two is free first. Even so, it still changes hands, and a picker can stand idle while the other zone is late.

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

### Which route, and which orders together?

Above, a picker walks in an S: up one aisle, down the next. When several orders wait, the oldest ones leave together. Both rules are easy to follow without a computer. Here each one meets a rule that needs one:

- **Shortest route.** It may turn back in an aisle, or enter it by both ends to skip a long gap in the middle. In aisles walked both ways, it is found with the method Ratliff and Rosenthal published in 1983.
- **Nearby orders.** The oldest order always leaves first. The others are chosen among the 20 oldest, one by one: each time, the one that lengthens the route the least.

On the usual days, picking several orders together is already on time. So they are also played with half as many orders again, 810 a day:

```
Orders taken  Route        One order at a time     Up to 4 orders a trip
oldest        S-shape      26.4% 117.1 m  52.2 min    60.6%  80.4 m  13.5 min
oldest        shortest     28.4% 111.2 m  46.3 min    72.7%  75.8 m   9.6 min
nearby        S-shape      26.4% 117.1 m  52.2 min    83.3%  78.0 m   9.2 min
nearby        shortest     28.4% 111.2 m  46.3 min    89.8%  74.3 m   7.5 min
```

**On busy days, choosing which orders leave together helps more than walking the shortest route.** Nearby orders bring 23 more points on time, the shortest route 12, and both together 29. Each of the three is better on all 30 days. Yet the shortest route saves more metres. The two do not help the same orders: a group of nearby orders leaves sooner, but an order far from the others can wait longer. With the shortest route, the longest wait goes from 24 to 26 minutes when nearby orders are taken first.

On the usual days, the shortest route takes one order at a time from 90.1% to 97.8% on time. Zones gain nothing: each picker has only three aisles, where the S is already almost the shortest.

### Can a program run the floor?

The rules above are fixed. The dispatcher compares possible trips instead. Each time a picker is free, it builds up to ten trips, gives each a score, exchanges orders one by one while the score rises, and sends the best one. The score is what the orders are worth for each hour of work: more when their promised time runs out, more for big orders, little for those already late.

**Left alone, it cheats.** An early version kept 93% of the orders on time on the busiest days by abandoning the others, some for more than three hours. So one rule comes first: whatever leaves, the orders left behind must still be able to leave within 45 minutes.

It was designed on 20 days, checked on 30 others, and then judged once on 30 days it had never played, with up to four orders per trip and the shortest route:

```
                              810 orders a day                945 orders a day
Orders chosen by           on time  longest wait           on time  longest wait
oldest orders                72.6%      22.4 min             45.6%      42.5 min
nearby orders                89.6%      28.5 min             61.8%      43.3 min
dispatcher                   97.9%      43.0 min             86.4%      43.0 min
careless settings            95.0%      43.0 min             79.7%      45.5 min
careless, tuning itself      97.2%      43.0 min             85.6%      43.9 min
```

**It beats the best simple rule on each of the 30 days**, by 8.2 points on average with 810 orders and 24.6 with 945. On the usual 540 orders, every rule is already at 100%.

**Somebody pays for it.** With 945 orders a day, about 111 orders wait more than 30 minutes, against 53 with nearby orders. And big orders remain the ones most often late: 75% of those with five items are on time, 98% of those with one.

**It can find its own settings.** Each evening, it plays its last five days again with one setting a little higher, then a little lower, and keeps what would have worked better. Started with careless settings, it catches up: over the last 10 days it does as well as the dispatcher tuned by hand, within 0.1 point. Started with good settings, it gains nothing.

**What did not work.** Before choosing a trip, the dispatcher also imagined how the day would go on, by playing orders of past days forward in the simulator. It needed 20 times more computing and did slightly worse, so this is gone.

The idea of scoring trips is not new. The dispatcher was improved in two rounds by three AI agents, a floor lead, a planner and a skeptic, who read the files of the training days and each proposed changes. Most were dropped after being measured. The program itself runs without any AI.

### Everything that happened, as CSV files

`orders.csv`, `trips.csv`, `hours.csv` and `decisions.csv` tell when each order arrived, waited and left, who carried it, and which trips the dispatcher compared before choosing. They can be saved from the page for a day or a week, with the settings on screen, or written from the terminal.

## Run it

You need a JDK 21.

```
./gradlew --quiet runJvm                  # compare the methods over 30 days
./gradlew --quiet runJvm --args="1"       # one day in detail, here seed 1
./gradlew --quiet runJvm --args="aisles"  # compare again with other rules in the aisles
./gradlew --quiet runJvm --args="zones"   # compare one and two pickers per zone
./gradlew --quiet runJvm --args="storage" # compare ways of storing the best sellers
./gradlew --quiet runJvm --args="choices" # compare routes, and ways of grouping orders
./gradlew --quiet runJvm --args="dispatcher" # compare the dispatcher with simple rules (a few minutes)
./gradlew --quiet runJvm --args="journal 1 7 dispatcher 150 build/week" # seven busy days as CSV files
./gradlew --quiet view                    # the 3D view, at http://localhost:8000
./gradlew allTests                        # tests of the simulator, on Java and on WebAssembly
./gradlew page                            # the page and the simulator together, in build/page
node --test "web/*.test.js"               # tests of the page, after the line above; needs Node 22
```

On Windows, use `.\gradlew` instead of `./gradlew`.

## The 3D view

The three methods play the same day side by side, ten times faster than real time. Orders waiting for a picker pile up at the front, and turn red once they are late. Click a warehouse to get closer, then a picker to see the order, the route and the shelves still to visit. Drag the bar at the bottom to move through the day.

The gear opens the settings: the rules of the aisles, the number of pickers, how many share a zone, the boxes per trip, the number of orders, where the best sellers are stored, the route, which orders leave together, and the next day. After each change the simulator plays the whole day again with the three methods, and the page shows it from the same moment.

The heat map shows how many items are taken at each position in the day. With "Improved", the products can be seen moving while the program looks for a better storage.

The page decides nothing. The simulator, compiled to WebAssembly, runs beside it and gives back where each picker is and when; the page only draws that. The tests of the simulator run on both sides, so the figures of the page are those of the terminal. It needs a browser with WebAssembly garbage collection, which recent versions of Chrome, Edge, Firefox and Safari have.

It starts with seed 22, the day closest to the average of the 30 for one order at a time.

Pickers may be drawn on top of each other. In a wide aisle they are free to cross, and people are drawn larger than life to be seen from above.

## How it works

1. `generateBaskets` invents what customers ask for in a day from a seed, before anything is simulated. `Storage` says where each product is kept, which turns this into orders. Every method then receives the same list.
2. `Simulation` keeps a list of future events sorted by time. It takes the next one, moves the clock to it, and does what it says. Two events at the same instant are handled in the order they were scheduled. The sorted list is `PriorityQueue`, a binary heap.
3. `WarehouseDay` reacts to two events: an order arrives, a picker returns. After each one, a free picker takes one or several waiting orders, depending on the method. `Batching` chooses which, or leaves it to the `Dispatcher`, which `SelfTuning` adjusts between two days. `ZonedDay` does the same with one queue per zone, and boxes that move from zone to zone.
4. `Warehouse` knows the floor: the shortest way between two stops, by the front or the back corridor, and the S-shaped order in which to visit the aisles. `Router` gives the route, and `ShortestTour` finds the shortest one. `Plan` lists what a picker sets out to do.
5. `Traffic` lets the pickers follow their plans under the rules of `AisleRules`, one aisle at a time, and `Walk` records where each of them is and when.
6. `DayReport` turns a day into figures, and `Comparison` puts the methods side by side, day by day. `StorageSearch` is the program that swaps products. `Journal` writes the CSV files.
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
| Zones | one picker for 3 aisles unless pickers share a zone, boxes carried by hand from one zone to the next |
| Orders | 540 a day, with a peak at 11:00, 1 to 5 items each |
| Demand | every product sells equally well, unless best sellers are chosen; then the same favourites every day |
| Route | S-shape, oldest orders first, unless another rule is chosen |
| Promise | ready within 15 minutes of arriving |
| Longest wait | the dispatcher lets no order wait more than 45 minutes for a picker, as long as that is possible |

The values were set so that the busy hours put the pickers under pressure. The percentages describe this invented warehouse, nothing else.

## What the model leaves out

- Pickers take no breaks and all work at the same speed.
- The two corridors and the packing station are never crowded, whatever the rules.
- Pickers follow their route even when the next aisle is busy. A person might fetch another item first.
- Nothing is ever out of stock.
- Best sellers stay the same all year, and no two products are bought together more often than others.
- Moving products to a better place takes no time.
- The number of orders in each hour is fixed; only their moments and contents change with the seed.
- Finding the shortest route takes no time, and pickers follow it without a mistake.
- The shortest route is the shortest walk. It does not look at who is already in an aisle.
- The dispatcher knows how long a trip will last, except for the time lost behind other pickers.
- The program that improves the storage measures walks in S-shape, whatever the route chosen.

## Next

- Trucks that leave at fixed times, instead of the same promise for every order.
- A comparison with published results, on a public set of problems.

## Authorship

This project was imagined and directed by Jalal Azouzout, and coded with Claude Code.
