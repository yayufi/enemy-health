# <img src="icon.png" alt="" width="48" height="32"> Enemy Health

**Shows the health of your current and previous enemies.** A clean, simple health bar that remembers who you were fighting.

<p><img src="docs/Gauntlet.png" alt="A Crystalline Spider at 6/12 health in the Gauntlet, half its bar yellow from a hit of 6, with a defeated Crystalline Bat above it" width="765"></p>

- **Your current enemy** has the red name. When you switch, the one before it moves aside and keeps the health it had.
- **Going back** to a previous enemy makes it the current one again.
- **Hit a whole group** with a barrage and the other enemies you hit show up too.
- **Recent damage** turns yellow for a moment, so you can see how much each hit took off.

## Put it anywhere

<p><img src="docs/Brutus.png" alt="Fighting Brutus with a wide health bar in the bottom left showing 49/58 and 84%" width="765"></p>

<p><img src="docs/White-Wolf-Mountain.png" alt="Three wolves side by side along the bottom of the game, the current White wolf on the right" width="765"></p>

Hold **Alt** and drag to move it. Hold **Alt** and right-click to put it back.

<p><img src="docs/Barrage.png" alt="Barraging Greater Nechryaels in the Catacombs of Kourend, with three health bars in a row above the game frame and other overlays lined up to the right" width="765"></p>

*Placed outside the game frame using the [Reframe](https://github.com/yayufi/reframe) plugin.*

## Settings

| Setting | What it does | Default |
| --- | --- | --- |
| **Enemies shown** | Your current enemy plus up to two others | 3 |
| **Previous enemies** | Where the others go: Left, Right, Above or Below | Left |
| **Show current health** | How much health is left | On |
| **Show max health** | How much it has when full | On |
| **Show percentage** | The health as a percentage | Off |
| **Show recent damage** | The health an enemy just lost, in yellow | On |
| **Fade timer** | How long an enemy stays after you leave it or it dies, 0 for no limit | 8 seconds |
| **Bar width** | Longer bars leave more room for long names | 155 |
| **Scale** | Makes everything bigger, text included | 100% |

## Good to know

- **Using Opponent Information too?** Untick **Show opponent health overlay** in its settings so you don't see two health bars.
- **A ~ before the health** means it's an estimate. For enemies with a lot of health, the game only shares a rough health bar.

## Feedback

Message `yayufi` on Discord or **Yayufi** in game.

<details>
<summary>Build and run locally</summary>

Use JDK 17 or 21. On Windows, run `Launch-Enemy-Health.cmd` to open the development client or `Test-Enemy-Health.cmd` to build and test without logging in.

On Linux or macOS, run these from the project folder:

```sh
./gradlew -PruneLiteVersion=1.13.10 clean build
./gradlew -PruneLiteVersion=1.13.10 run
```

</details>

## License

Enemy Health's source code is licensed under the [BSD 2-Clause license](LICENSE). The Gradle wrapper has its own [license](gradle/GRADLE-LICENSE.txt) and [notice](gradle/GRADLE-NOTICE.txt).

> Created using intellectual property belonging to Jagex Limited under the terms of Jagex's Fan Content Policy. This content is not endorsed by or affiliated with Jagex.
