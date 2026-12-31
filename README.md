# <img src="icon.png" alt="" width="48" height="32"> Enemy Health

Improved health overlay for enemies.

<p><img src="docs/Unicorn.png" alt="Fighting a Unicorn, with its name, 5/19 health and the last hit in yellow in the Thin overlay above the chat" width="765"><br>
<em>Reads monsters and their health straight from the game, so new ones work on day one.</em></p>

[Patch notes](#patch-notes)

<br>

## Choose from two styles

Shows recent damage inflicted.

<p><img src="docs/Styles.png" alt="The same Hill Giant at 24/35 health in the Thin and Modern styles, with the last hit in yellow" width="765"></p>

<br>

## Coming soon: Native style

<p><img src="docs/Native.png" alt="A Hill Giant at 24/35 health in the Native style, a box with the name above the health" width="765"></p>

<br>
<br>

## Feedback and support

Found a bug or have an idea? Message **yayufi** on Discord or **Yayufi** in game.

<details>
<summary>Build and run locally</summary>

Use JDK 17 or 21. On Windows, run **Launch-Enemy-Health.cmd** to open the development client or **Test-Enemy-Health.cmd** to build and test without logging in.

On Linux or macOS, run these from the project folder:

```sh
./gradlew -PruneLiteVersion=1.13.10 clean build
./gradlew -PruneLiteVersion=1.13.10 run
```

</details>

<br>

## License

Enemy Health's source code is licensed under the [BSD 2-Clause license](LICENSE). The Gradle wrapper has its own [license](gradle/GRADLE-LICENSE.txt) and [notice](gradle/GRADLE-NOTICE.txt).

> Created using intellectual property belonging to Jagex Limited under the terms of Jagex's Fan Content Policy. This content is not endorsed by or affiliated with Jagex.

<a id="patch-notes"></a>[All patch notes](CHANGELOG.md)
