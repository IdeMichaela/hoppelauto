# Mitmachen / Contributing

*[English below](#english)*

Fehlerberichte und Ideen gern als Issue, größere Änderungen bitte vorher besprechen. Pull Requests bitte an den Branch `development`; auf `main` liegt immer die veröffentlichte Fassung.

- **Für kleine Kinder:** Alles muss ohne Lesen bedienbar sein. Keine Werbung, Käufe, Links nach außen oder Datensammlung.
- **Keine neuen Berechtigungen** und keine Laufzeit-Bibliotheken ohne guten Grund.
- **Spielregeln** gehören nach `model` und bekommen einen Test. Aufbau: [README](README.md#aufbau).
- **Texte** immer in `values` (Englisch) und `values-de`. Kommentare im Code auf Deutsch.
- `./gradlew testDebugUnitTest lintDebug` muss durchlaufen.
- Wer `Music.kt` ändert, erneuert bitte auch die Hörbeispiele: `./gradlew testDebugUnitTest --tests "*MusicTest*" -PwriteMusic`
- Was man beim Spielen bemerkt, kommt nach `CHANGELOG.md` unter „Unveröffentlicht“, auf Deutsch und Englisch.

Beiträge werden unter der EUPL-1.2 veröffentlicht.

---

## English

Bug reports and ideas are welcome as issues, please discuss larger changes first. German or English, as you like. Open pull requests against the branch `development`; `main` always holds the released version.

- **Made for small children:** everything must work without reading. No ads, purchases, external links or data collection.
- **No new permissions** and no runtime libraries without a good reason.
- **Game rules** belong into `model` and get a test. Structure: [README](README.en.md#build).
- **Texts** always go into both `values` (English) and `values-de` (German). Code comments are in German.
- `./gradlew testDebugUnitTest lintDebug` must pass.
- When you change `Music.kt`, please renew the samples too: `./gradlew testDebugUnitTest --tests "*MusicTest*" -PwriteMusic`
- Anything players notice goes into `CHANGELOG.md` under “Unreleased”, in German and English.

Contributions are published under the EUPL-1.2.
