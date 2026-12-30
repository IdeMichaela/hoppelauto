# Veröffentlichen

Texte und Bilder liegen einmal unter `fastlane/metadata/android` und gelten für beide Stores.
`TextsTest` prüft bei jedem Testlauf, dass sie vollständig sind und in die Grenzen passen.

## Jede Version

1. `versionName` und `versionCode` in `app/build.gradle.kts` erhöhen.
2. In `CHANGELOG.md` den Abschnitt „Unveröffentlicht“ in die neue Version umbenennen, mit Datum.
3. Kurzfassung nach `fastlane/metadata/android/{de-DE,en-US}/changelogs/<versionCode>.txt`, höchstens 500 Zeichen.
4. `./gradlew testDebugUnitTest lintDebug assembleRelease bundleRelease`
5. `development` hochladen. Auf GitHub unter Actions prüfen, ob CI durchläuft, sonst dort von Hand starten. Dann als einen Commit in `main` übernehmen
   und `main` zurück nach `development` holen, sonst gibt es bei der nächsten Version Konflikte:

   ```bash
   git switch main && git merge --squash development && git commit -m "Version <versionName>" && git push
   git switch development && git merge main && git push
   ```
6. Auf `main` das Tag `v<versionName>` setzen und hochladen. Ein veröffentlichtes Tag nie mehr ändern, lieber eine neue Version machen.
7. Erst jetzt aus genau diesem Stand das App Bundle für Google Play und die APK für GitHub bauen und signieren.
8. Auf GitHub ein Release zum Tag anlegen und die signierte APK als `hoppelauto-<versionName>.apk` anhängen. Fertige Dateien gehören nie ins Repository.

## Google Play

**Einmal vorbereiten**

- Schlüssel zum Hochladen mit `keytool` erzeugen und an zwei Orten sichern. In `keystore.properties` im Projektordner eintragen (wird nie eingecheckt):

  ```properties
  storeFile=upload.jks
  storePassword=…
  keyAlias=upload
  keyPassword=…
  ```
- In der Play Console die App anlegen und das erste App Bundle von Hand hochladen, vorher kann fastlane nichts tun.
- Dienstkonto mit Zugriff auf die App anlegen, Schlüssel als `fastlane/play-key.json` speichern (wird nie eingecheckt).

**Angaben in der Play Console**

| Frage                     | Antwort                                                                   |
|---------------------------|---------------------------------------------------------------------------|
| Datenschutzerklärung      | `https://github.com/IdeMichaela/hoppelauto/blob/main/PRIVACY.md`          |
| Datensicherheit           | keine Daten erhoben, keine Daten geteilt                                  |
| Werbung, Käufe in der App | nein                                                                      |
| Zugriff auf die App       | alles ohne Anmeldung nutzbar                                              |
| Zielgruppe                | Kinder; damit gilt die Richtlinie für Familien                            |
| Altersfreigabe            | Fragebogen für Spiele ausfüllen: keine Gewalt, kein Austausch mit anderen |

Private Entwicklerkonten, die nach dem 13. November 2023 angelegt wurden, brauchen vor der Veröffentlichung einen geschlossenen Test mit
mindestens 12 Personen über 14 Tage ([Google](https://support.google.com/googleplay/android-developer/answer/14151465)). Alle 12 müssen
durchgehend angemeldet bleiben, deshalb besser 15 bis 20 einladen: Familie, Freundeskreis, Eltern aus Kita und Schule. Wer mitmacht, braucht ein
Android-Gerät und ein Google-Konto.

**Hochladen** mit [fastlane](https://docs.fastlane.tools/actions/upload_to_play_store/)

| Zweck                         | Befehl              |
|-------------------------------|---------------------|
| Nur prüfen                    | `fastlane check`    |
| Entwurf für den internen Test | `fastlane internal` |
| Nur Texte und Bilder          | `fastlane texts`    |

## F-Droid

F-Droid baut und signiert selbst aus dem Tag und holt Texte und Bilder aus dem Repository. Dieses Repository verwendet Git mit SHA-256, damit
kommen die Werkzeuge von F-Droid noch nicht zurecht (Stand Dezember 2026). Deshalb bekommt F-Droid eine Kopie mit SHA-1, zum Beispiel
`hoppelauto-mirror`. Git kann nicht direkt zwischen beiden Formaten übertragen, die Kopie wird bei jeder Version so aufgefrischt:

```bash
git init --bare --object-format=sha1 ../hoppelauto-mirror.git   # nur beim ersten Mal
git fast-export --signed-tags=strip --signed-commits=strip main --tags | git -C ../hoppelauto-mirror.git fast-import --force
git -C ../hoppelauto-mirror.git push https://github.com/IdeMichaela/hoppelauto-mirror.git main --tags
git -C ../hoppelauto-mirror.git rev-parse 'v1.0.0^{commit}'     # dieser Hash gehört unten zu commit
```

Zur Aufnahme einen Merge Request an
[fdroiddata](https://gitlab.com/fdroid/fdroiddata) stellen, mit der Datei `metadata/com.github.idemichaela.hoppelauto.yml`:

```yaml
Categories:
  - Casual Game
  - Educational Game
License: EUPL-1.2
AuthorName: Michaela Ide
SourceCode: https://github.com/IdeMichaela/hoppelauto
IssueTracker: https://github.com/IdeMichaela/hoppelauto/issues
Changelog: https://github.com/IdeMichaela/hoppelauto/blob/HEAD/CHANGELOG.md

RepoType: git
Repo: https://github.com/IdeMichaela/hoppelauto-mirror.git

Builds:
  - versionName: 1.0.0
    versionCode: 1
    commit: <Hash aus der Kopie>
    subdir: app
    gradle:
      - yes

AutoUpdateMode: Version
UpdateCheckMode: Tags
CurrentVersion: 1.0.0
CurrentVersionCode: 1
```

Weil jeder Store mit einem eigenen Schlüssel signiert, lässt sich die App nicht über die aus dem anderen Store installieren.

## Bilder für die Stores

Nach Änderungen am Aussehen des Spiels alle Bilder außer dem Icon neu malen, ohne Gerät und in beiden Sprachen (dauert rund eine Minute):

```bash
./gradlew testDebugUnitTest --tests "*StorePicturesTest*" -PwritePictures
```

Die Szenen stehen in `StorePicturesTest.kt`. Strecke und Aufgaben sind zufällig, deshalb die Bilder vor dem Einchecken ansehen und bei Bedarf noch
einmal malen.

| Bild                                            | Größe                                              |
|-------------------------------------------------|----------------------------------------------------|
| `icon.png`                                      | 512 × 512                                          |
| `featureGraphic.png`                            | 1024 × 500                                         |
| `phoneScreenshots/1.png` bis `8.png`            | 1920 × 1080 (16:9)                                 |
| `sevenInchScreenshots`, `tenInchScreenshots`    | 2560 × 1440 (16:9), beide Ordner gleich            |
| `play-foldable`: `1x1`, `4x3`, `16x10`, `10x16` | 2048 × 2048, 2048 × 1536, 1920 × 1200, 1200 × 1920 |

Bilder für Foldables liegen in `fastlane/play-foldable`, mit dem Seitenverhältnis im Namen. Die Play Console verlangt sie aufgeklappt in 1:1 und 4:3 und
zugeklappt hochkant in 10:16. fastlane kennt diese Art noch nicht, sie
werden in der Play Console von Hand hochgeladen. Ab April 2027 verlangt Google davon mindestens drei, bei Spielen je eines in 1:1, 4:3 und 16:10.
Ab August 2027 müssen Spiele außerdem auf großen Bildschirmen in jeder Fensterform gut laufen
([Ankündigung](https://developer.android.com/blog/posts/elevating-game-quality-foldables-large-screens-google-play)).

Alle als PNG ohne Transparenz ([Vorgaben von Google](https://support.google.com/googleplay/android-developer/answer/9866151)).
