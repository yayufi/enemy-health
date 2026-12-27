# <img src="icon.png" alt="" width="48" height="32"> Enemy Health

**Shows the health of your current and previous enemies.** A clean, simple health bar that remembers who you were fighting.

**Future-proof.** It reads enemies and their health bars straight from the game, so new monsters work the day they come out.

<p><img src="docs/Unicorn.png" alt="Fighting a Unicorn with a thick health bar at the top of the game showing 16/19, with the last hit of 3 in yellow" width="765"></p>

The sword marks your current enemy, and the yellow depicts the most recent damage inflicted.

Want to see more than one? Set **Enemies shown** to 2 or 3. The last enemies you fought stay on screen with the health you left them at, and so do the ones you barrage.

## Put it anywhere

<p><img src="docs/Gauntlet.png" alt="Thin health bars at the top of the Gauntlet: a Crystalline Spider at 6/12 health with a sword and a red name, and a defeated Crystalline Bat above it" width="765"></p>

Prefer these slimmer bars? Enable **Thin bars**.

<p><img src="docs/Brutus.png" alt="Fighting Brutus with a thin, wide health bar in the bottom left showing 49/58 and 84%" width="765"></p>

<p><img src="docs/Barrage.png" alt="Barraging Greater Nechryaels in the Catacombs of Kourend, with three health bars in a row above the game frame and other overlays lined up to the right" width="765"></p>

*Placed outside the game frame using the [Reframe](https://runelite.net/plugin-hub/show/reframe) plugin.*

## Good to know

- **Using Opponent Information too?** Untick **Show opponent health overlay** in its settings so you don't see two health bars.
- **A ~ before the health** means it's an estimate. For enemies with a lot of health, the game only shares a rough health bar.
- **Brand new monsters** show a percentage until RuneLite knows their max health.

## Feedback and support

Found a bug or have an idea? Message **yayufi** on Discord or **Yayufi** in game.

Enjoying Enemy Health? [Support the project](https://ko-fi.com/yayufi).

<details>
<summary>Build and run locally</summary>

Use JDK 17 or 21. On Windows, run **Launch-Enemy-Health.cmd** to open the development client or **Test-Enemy-Health.cmd** to build and test without logging in.

On Linux or macOS, run these from the project folder:

```sh
./gradlew -PruneLiteVersion=1.13.10 clean build
./gradlew -PruneLiteVersion=1.13.10 run
```

</details>

## License

Enemy Health's source code is licensed under the [BSD 2-Clause license](LICENSE). The Gradle wrapper has its own [license](gradle/GRADLE-LICENSE.txt) and [notice](gradle/GRADLE-NOTICE.txt).

> Created using intellectual property belonging to Jagex Limited under the terms of Jagex's Fan Content Policy. This content is not endorsed by or affiliated with Jagex.
