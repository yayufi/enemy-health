# <img src="icon.png" alt="" width="48" height="32"> Enemy Health

**Enemy health, the way it should look.**

Reads monsters and their health straight from the game, so new ones work on day one.

<p><img src="docs/Unicorn.png" alt="Fighting a Unicorn, with its name and 9/19 health above a thin green and red bar over the chat" width="765"></p>

## Choose from three styles

Shows recent damage inflicted.

<p><img src="docs/Styles.png" alt="The same Hill Giant at 24/35 health in the Thin, Modern and Native styles, with the last hit in yellow or, in Native, gray" width="765"></p>

## Show up to three enemies at once

<p><img src="docs/Barrage.png" alt="Barraging Greater Nechryaels in the Catacombs of Kourend, with three health bars in a row above the game frame and other overlays lined up to the right" width="765"></p>

*Placed outside the game frame using the [Reframe](https://runelite.net/plugin-hub/show/reframe) plugin.*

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
