# Night Fair – how progress lasts for months

## Levels never run out
Every tent builds its levels from `(tent, number)`. The same number always gives the same level, and there is no last level.
Tests build levels 1–400 of every tent and check that:
- every wagon can be packed;
- every hall of mirrors can be solved, because halls are built backwards from the solved state by pulling things out of place, and the halls of levels 1–1000 are chosen with a solver so that the fewest pushes grow from 3 to about 11 (`game/mirrors/Halls.kt`, written by the MakeHalls test with `-Phalls`);
- bots win match-three, gallery and balloon levels often enough.

## Difficulty (`game/Curve.kt`)
- It climbs quickly over the first ~100 levels, then slowly (`1 - e^(-n/140)`).
- Inside every ten levels it follows a saw-tooth: a hard level is always followed by a breather.
- A level that brings a new rule is easy on purpose: it teaches the rule.

## New rules keep arriving
Each tent has 10–13 rules that open further and further apart:

| Tent | Rules open at levels |
|---|---|
| Caramel stall (match three) | 1, 4, 9, 14, 22, 32, 48, 66, 90, 118, 150, 190, 240 |
| Shooting gallery (bubbles) | 1, 4, 8, 16, 28, 42, 58, 78, 100, 130, 170, 220 |
| Balloons (2048) | 1, 10, 22, 36, 54, 76, 100, 130, 165, 210 |
| Hall of mirrors (beam sokoban) | 1, 5, 12, 20, 34, 52, 78, 110, 150, 200 |
| Wagons (packing) | 1, 8, 16, 30, 48, 70, 92, 120, 155, 200 |

After a rule arrives it shows up in most of the next 8 levels, then in about 40% of levels. From the "mix" level on, rules combine.

## Looks change, so nothing gets stale (`ui/Look.kt`)
- Every tent has 4 painted backdrops. The backdrop changes every 20 levels and with every new town.
- Match three has 3 sweet sets, the gallery 3 lantern sets, the mirror hall 5 floor-wall-crate sets and the wagons 4 colourings. The set changes every 30 levels and with every new town.
- The fair square is a different painted town after each move.

## Pace
At about 2–3 levels per tent a day, a player meets a tent's last new rule after about 3 months.

| Player | Stars a day | Time to the 12th town (2700 ★) |
|---|---|---|
| Daily, ~12 levels | ~29 | ~3 months |
| Casual, ~5 levels | ~12 | ~7 months |

After the capital the road goes around again (lap 2, +3000 ★).

Meanwhile:
- pets are bought from town prize shelves, one or two per town, at 30–120 tickets;
- the moon rabbit comes only after a full Great Night, about once a month;
- friendship takes weeks: feeding, patting and help give XP, and 10 hearts take about 108 XP.

## Daily loop without punishment
- Three guest notes a day. Unfinished ones just disappear.
- The lantern over the gate shows how many of the last 7 evenings you played. It never goes out.
- The Great Night comes on the real full moon: one harder level per tent.
- No energy, no lives, no ads. Undo is free, and so is retrying a lost level.
