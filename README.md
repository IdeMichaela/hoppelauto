# Hoppelauto

*[English](README.en.md)*

Ein Hügel-Fahrspiel für kleine Kinder im Comic-Stil, für Android. Ohne Werbung, ohne Käufe, ohne Internet, ohne Berechtigungen.

- **Fahren:** rechts tippen fährt vorwärts, links rückwärts. Über Schanzen springen; wer zu schnell über einen steilen Hügel (mit Warnschild) fliegt, überschlägt sich und bleibt auf dem Dach liegen. Mit Glück landet das Auto auf den Rädern und fährt weiter. Auch zu viel Gas in der Luft kippt das Auto um. Unterwegs Münzen und Benzin sammeln; schnelles Fahren braucht mehr Benzin.
- **Springen:** Das Auto fährt von selbst, Tippen springt über Hindernisse und Schluchten. Mit der Strecke wird es etwas schneller, aber nur bis zu einer Grenze. Bei weiten Doppelhindernissen hilft der Doppelsprung: in der Luft noch einmal tippen.
- **Bonus-Aufgaben beim Fahren und Springen:** Ab und zu kommt eine zufällige Aufgabe wie „Sammle 3 blaue Sterne“. Richtiges macht „Pling“ und wird gezählt, bei Falschem macht es „Dö-döm“, das Auto wackelt und wird kurz langsamer. Ausweichen geht auch: Beim Fahren schweben die Sachen auf und ab, oben passt das Auto darunter durch; beim Springen hüpft man darüber. Ist sie geschafft, gibt es ein paar Münzen und die Fahrt geht normal weiter. Übt Farben, Formen und Zählen.
- **Garage:** Fahrzeug, Farbe, Reifen, Aufkleber, Dach-Extra, Kopf (Kind mit verschiedenen Hautfarben oder Tier), Frisur, Haar- und Fellfarbe, Mütze und Landschaft (Wiese, Eis, Matsch, Nacht, Stadt, Wolkenstadt, Unterwasser) aussuchen. Antippen probiert ein Teil an, ein Tipp auf den Preis kauft es mit gesammelten Münzen.
- **Ohne oder mit Ende:** Beim ersten Start zeigen zwei kleine Filme den Unterschied. „Ohne Ende“ (für die Kleinsten) geht nach jedem Fehler weiter, „Mit Ende“ (für Größere) nicht.
- **Für Eltern** (Info-Knopf): Soundeffekte, Musik, Bonus-Aufgaben und „Ohne Ende spielen“ an- und ausschalten. In der Debug-Version lassen sich dort auch alle Teile freischalten und der Spielstand zurücksetzen.
- **Barrierefrei:** Knöpfe, Autoteile und Aufgaben sind für TalkBack und Schaltersteuerung beschriftet; Pfeiltasten, Leertaste und Spielcontroller gehen auch. Farben, die man bei Farbenfehlsichtigkeit leicht verwechselt, stehen sich in Aufgaben nie gegenüber.
- Auf dem Handy im Querformat, auf Tablets und aufgeklappten Foldables quer und hochkant.
- Deutsch und Englisch, ab Android 8.0.

| Startseite                                                                                                                   | Fahren                                                                         |
|------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------|
| ![Startbildschirm mit den Kästen Fahren, Springen und Garage](fastlane/metadata/android/de-DE/images/phoneScreenshots/1.png) | ![Modus Fahren](fastlane/metadata/android/de-DE/images/phoneScreenshots/2.png) |

## Bauen

Mit Android Studio: Projekt öffnen, synchronisieren, Konfiguration „Hoppelauto“ starten. Auf der Kommandozeile:

| Zweck                        | Befehl                                  |
|------------------------------|-----------------------------------------|
| Tests und Lint               | `./gradlew testDebugUnitTest lintDebug` |
| Debug-Version                | `./gradlew assembleDebug`               |
| Release-Version (unsigniert) | `./gradlew assembleRelease`             |

Die Tests laufen ohne Gerät. `GameTest` spielt dabei mit [Robolectric](https://robolectric.org) die ganze App durch.

## Aufbau

Alles unter `app/src/main/java/com/github/idemichaela/hoppelauto`. Keine Spiel-Engine und keine Laufzeit-Bibliothek außer Kotlin.

| Paket    | Aufgabe                                                                                                 |
|----------|---------------------------------------------------------------------------------------------------------|
| `model`  | Spielregeln und Autoteile, reines Kotlin ohne Android, durch Tests abgedeckt                            |
| `data`   | Spielstand und Einstellungen auf dem Gerät                                                              |
| `sound`  | berechnet Geräusche und Musik (je Landschaft eine eigene) und spielt sie ab; ohne Tondateien in der App |
| `render` | zeichnet Autos, Landschaft und Knöpfe auf den Canvas; es gibt keine Bilddateien                         |
| `ui`     | Bildschirme, Spielschleife und Elternseite                                                              |

`model` kennt keine andere Schicht, `ui` verbindet alle.

### Musik

Die App berechnet ihre Musik beim Spielen selbst: Melodien, Instrumente und Geräusche jeder Landschaft stehen in [`Music.kt`](app/src/main/java/com/github/idemichaela/hoppelauto/sound/Music.kt).

Die WAV-Dateien im Ordner [`musik`](musik) sind nur Hörbeispiele. Die App benutzt sie nicht, und sie sind nicht in ihr enthalten. Wer die Musik ändern will, ändert `Music.kt`; die Hörbeispiele erneuert man danach mit `./gradlew testDebugUnitTest --tests "*MusicTest*" -PwriteMusic`.

## Lizenz

[EUPL-1.2](LICENSE), © 2026 Michaela Ide. Fremde Bestandteile: [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).
[Impressum](https://idemichaela.github.io/impressum/). Datenschutz: [PRIVACY.md](PRIVACY.md). Barrierefreiheit: [ACCESSIBILITY.md](ACCESSIBILITY.md). Änderungen: [CHANGELOG.md](CHANGELOG.md). Mitmachen: [CONTRIBUTING.md](CONTRIBUTING.md). Veröffentlichen: [RELEASING.md](RELEASING.md).
