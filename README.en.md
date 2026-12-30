# Hoppelauto

*[Deutsch](README.md)*

A cartoon hill driving game for small children, for Android. No ads, no purchases, no internet, no permissions.

- **Drive:** tap right to go forward, left to go backward. Jump off ramps; flying over a steep hill (with a warning sign) too fast makes the car roll over and stay on its roof, and so does too much gas in the air. With some luck it lands on its wheels and drives on. Collect coins and fuel on the way; driving fast uses more fuel.
- **Jump:** the car drives by itself, tap to jump over obstacles and gorges. It gets a bit faster with the distance, but only up to a limit. Wide double obstacles need a double jump: tap again in the air.
- **Bonus tasks while driving and jumping:** now and then a random task such as “Collect 3 blue stars” appears. The right things chime and are counted, wrong ones play a low “duh-dum”, make the car wobble and slow it down for a moment. They can be avoided too: while driving the things float up and down and the car fits underneath, in jump mode you hop over them. Finishing it earns a few coins and the ride simply goes on. Practices colors, shapes and counting.
- **Garage:** choose vehicle, color, wheels, stickers, roof extras, head (child with various skin colors, or animal), hairstyle, hair and fur color, hat and the world (meadow, ice, mud, night, city, cloud city, underwater). Tap a part to try it on, tap its price to buy it with collected coins.
- **Endless or with an end:** on the first start two short animations show the difference. “Endless” (for the youngest) goes on after every mistake, “With an end” (for older kids) does not.
- **For parents** (info button): switch sound effects, music, bonus tasks and “Endless play” on or off. The debug version can also unlock all parts and reset the game there.
- **Accessible:** buttons, car parts and tasks are labeled for TalkBack and Switch Access; arrow keys, space bar and game controllers work too. Colors that are easily confused with color blindness are never set against each other in tasks.
- Landscape on phones, landscape and portrait on tablets and unfolded foldables.
- German and English, Android 8.0 or newer.

## Build

Open the project in Android Studio, sync and start the configuration “Hoppelauto”, or run `./gradlew assembleDebug`.
Tests and lint: `./gradlew testDebugUnitTest lintDebug`.

The game rules are in the package `model` (plain Kotlin, tested), drawing in `render`, sounds and music in `sound`, storage in `data` and
screens in `ui`. All graphics and sounds are computed, the app uses no image or audio files for them. Code comments are in German.

The music is computed by the app while playing, see [`Music.kt`](app/src/main/java/com/github/idemichaela/hoppelauto/sound/Music.kt). The WAV files in the folder [`musik`](musik) are
only samples to listen to: the app neither uses nor contains them, and after changing `Music.kt` they are renewed with
`./gradlew testDebugUnitTest --tests "*MusicTest*" -PwriteMusic`.

## License

[EUPL-1.2](LICENSE), © 2026 Michaela Ide. Third-party components: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
[Legal notice](https://idemichaela.github.io/impressum/). Privacy: [PRIVACY.md](PRIVACY.md). Accessibility: [ACCESSIBILITY.md](ACCESSIBILITY.md). Changes: [CHANGELOG.md](CHANGELOG.md). Contributing: [CONTRIBUTING.md](CONTRIBUTING.md).
