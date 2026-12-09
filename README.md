<div align="center">

<img src="docs/logo.png" width="96" alt="Night Fair" />

# Night Fair

### Seven puzzle tents of a travelling fair that opens only at night

[Website](https://bigdevwhale.github.io/stillcraft/apps/nightfair/) · [Download APK](https://github.com/bigdevwhale/nightfair/releases/latest/download/NightFair.apk) · [Русский](README.ru.md) · [Changelog](CHANGELOG.md)

</div>

A fair rolls from town to town after dark. Each tent is its own small puzzle game with hundreds of numbers in its programme, and new rules arrive every few dozen of them, so a tent stays fresh for months. Stars from every tent move the whole fair down the road to the next town.

No ads, no purchases, no internet.

<p align="center">
<img src="docs/screenshots/en/1-fair.png" width="200" alt="The fair">
<img src="docs/screenshots/en/2-caramel.png" width="200" alt="Caramel stall">
<img src="docs/screenshots/en/3-garlands.png" width="200" alt="Garlands">
</p>

## The tents

- **Caramel stall.** Swap sweets to make rows of three, melt glaze and fill orders.
- **Shooting gallery.** Fire paper lanterns at the wall, bounce them off the sides and drop whole clusters.
- **Balloon stand.** Slide the balloons, merge equal ones and fill the orders hanging above.
- **Wagons.** Turn and pack every crate into the wagon without a single gap.
- **Hall of mirrors.** Push mirrors and crates so the lantern's beam reaches the crystal.
- **Garlands.** Turn pieces of wire until current from the dynamo lights every bulb.
- **Flags.** Pull a thread between spools of one colour, never crossing, until the whole cloth is woven.

## Around the fair

- **The road.** Twelve towns, from Sleepy Ford to the Fair Capital. Stars move the fair on, and new tents open in new towns.
- **Pets.** Prizes from the shelf come alive. Send one to a tent and tap it mid-game: it makes a move for you. A spark per move; pat or feed it to get sparks back.
- **Guests.** Every evening three guests leave notes with small requests and pay in tickets.
- **The Great Night.** On the real full moon every tent shows one special number, and the moon rabbit comes to those who play them all.

<p align="center">
<img src="docs/screenshots/en/4-flags.png" width="200" alt="Flags">
<img src="docs/screenshots/en/5-pet.png" width="200" alt="A pet">
<img src="docs/screenshots/en/6-road.png" width="200" alt="The fair's road">
</p>

The pictures were painted by a neural network from our descriptions.

## Install

Download [NightFair.apk](https://github.com/bigdevwhale/nightfair/releases/latest/download/NightFair.apk) on a phone with Android 9 or newer, open it and allow installs from that source when Android asks.

## Privacy

The game sends nothing anywhere: stars, pets and tickets stay on the phone. See [PRIVACY.md](PRIVACY.md).

## Building

```bash
./gradlew assembleDebug                      # app.nightfair.dev, next to a real install
./gradlew assembleDebug -Popenall            # the same with every tent and town open
./gradlew assembleDebug -Pdemo -Pdemolang=ru # app.nightfair.demo with sample progress, for screenshots
tools/capture.sh ru                          # the README screenshots from the demo build
./gradlew testDebugUnitTest                  # level generators: every level solvable, bot win rates
./gradlew assembleRelease                    # signed when SIGNING_* variables are set
```

Levels are generated from the tent and the number, with a shared difficulty curve in `game/Curve.kt` (see [docs/PROGRESSION.md](docs/PROGRESSION.md)). The art comes from `tools/gen_art.py` and `tools/cut.py`.

Part of [StillCraft](https://bigdevwhale.github.io/stillcraft/), small free apps without ads.

## License

[MIT](LICENSE)
