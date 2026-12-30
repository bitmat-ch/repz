<p align="center">
  <img src="assets/logo.svg" alt="repz-Logo" width="112" height="112">
</p>

<h1 align="center">repz</h1>

<p align="center">
  <strong>Liegestütz-, Klimmzug-, Sit-up- und Plank-Tracker für Android.</strong>
</p>

<p align="center">
  <a href="https://github.com/bitmat-ch/Push-up-App/actions/workflows/ci.yml?query=branch%3Amain"><img src="https://github.com/bitmat-ch/Push-up-App/actions/workflows/ci.yml/badge.svg?branch=main" alt="Build-Status von main"></a>
  <a href="https://github.com/bitmat-ch/Push-up-App/releases/latest"><img src="https://badgen.net/github/tag/bitmat-ch/Push-up-App?label=Version" alt="Neueste Version"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/Lizenz-MIT-blue" alt="MIT-Lizenz"></a>
</p>

Sessions mit 5 Sets und Pausen, Zählen per Nasentipp oder Näherungssensor (Liegestütze), per Bewegung (Sit-ups) oder von Hand. Planks nach Zeit.
Paket bleibt `app.liegestuetze` (sonst kein Update über ältere Versionen möglich).

## Bauen
Mit Gradle (Wrapper liegt bei) und JDK 17 oder neuer. Android Studio öffnet das Projekt direkt.
Auf der Kommandozeile muss `ANDROID_HOME` auf das Android SDK zeigen, fehlende SDK-Teile lädt Gradle nach.

    ./gradlew assembleDebug              # „repz Test“ -> app/build/outputs/apk/debug/app-debug.apk
    ./gradlew testDebugUnitTest          # Tests
    KS_PASS=... ./gradlew assembleRelease  # signiert -> app/build/outputs/apk/release/app-release.apk

Unter Windows `gradlew.bat` statt `./gradlew`. Version und `versionCode` kommen aus `BuildInfo.kt`.
Reine Framework-Views, außer der Kotlin-Standardbibliothek keine Bibliotheken in der App.
Alles in Kotlin (`app/src/main/kotlin`): Daten und Logik in `data/`, Bausteine der Oberfläche in `Ui.kt`, ein Bildschirm pro `…Activity.kt`.

Signiert mit keystore/release.jks (oder `KEYSTORE=<Pfad>`, Schlüssel-Alias `app`, nicht im Repo, Passwort per KS_PASS=... übergeben). Für Updates immer denselben Keystore verwenden,
sonst lässt Android das Update nicht über die alte Version installieren.

## Release
Releases baut GitHub Actions (`.github/workflows/release.yml`), nicht der eigene Rechner:

1. Version in `BuildInfo.kt` setzen und die Änderungen in `CHANGELOG.md` unter `## [x.y.z]` eintragen (aus `[Unreleased]` verschieben).
2. Committen, dann Tag pushen: `git tag v1.1.0 && git push origin v1.1.0`
3. Der Workflow prüft, dass Tag, `BuildInfo.VERSION` und Changelog zusammenpassen, baut und signiert die APK
   und legt ein GitHub-Release mit `repz-x.y.z.apk` und dem Changelog-Abschnitt als Text an.

`versionCode` wird aus der Version berechnet (1.1.0 → 10100, 1.2.3 → 10203) und steigt so mit jedem Release.
Signiert wird mit demselben `release.jks`, hinterlegt als Repository-Secrets `KEYSTORE_BASE64` (Keystore, base64) und `KS_PASS`.
Jeder Pull Request wird zusätzlich gebaut (`ci.yml`, mit Wegwerf-Schlüssel), damit ein kaputter Build vor dem Release auffällt.

### Pull Request auf dem Handy testen
Der CI-Lauf eines Pull Requests stellt unter „Artifacts“ 7 Tage lang `repz-test-pr<Nummer>` bereit (ZIP mit APK, GitHub-Login nötig).
„repz Test“ hat eine eigene App-ID (`app.liegestuetze.test`) und eigene Daten und lässt sich neben repz installieren.
Vor einer neueren Testversion die alte deinstallieren, der Schlüssel wechselt mit jedem Lauf.

Was sich wann geändert hat: [CHANGELOG.md](CHANGELOG.md), Downloads unter [Releases](../../releases).

## Lizenz
[MIT](LICENSE). Die Schrift Sora steht unter der SIL Open Font License, siehe [Sora-OFL.txt](app/src/main/assets/fonts/Sora-OFL.txt).

## Annahmen
- Klimmzug-Niveaus: Liegestütz-Werte x 0,35 (geschätzt, mit ≈ markiert, frei änderbar). Start: Niveau 1-1 (Normal).
- Sit-up-Niveaus: gleiche Werte wie Liegestütze (geschätzt, mit ≈ markiert). Start: Niveau 1-1 (Normal). Pausen, Vorlagen und Zuwachs wie bei Liegestützen.
- Planks: Werte sind Sekunden. Niveaus = Liegestütz-Werte × 3 s, auf 5 s gerundet, mind. 10 s (geschätzt). Zuwachs im Plan mit den Grenzen 45, 90 und 150 s, mindestens +5 s pro Woche. 5 s Countdown vor jedem Set.
- Sit-ups zählen: Oberkörper über 55° gegenüber der Startlage, dann zurück unter 25°. Gezählt wird beim Ablegen, damit Hinlegen und Aufstehen nicht zählen. Dauert es vom Aufrichten bis zum Ablegen über 5 s (im geführten Modus länger als das Tempo), war es das Handy und zählt nicht. Schnelles Weglegen am Ende kann mitzählen: In der Pause und vor dem Speichern lässt sich die Zahl mit −1 / +1 korrigieren. Winkel und Zeiten sind Startwerte.
- Letzter Satz der eingebauten Niveaus ist offen ("mindestens").
- Kalorien: 0,4 kcal pro Liegestütz, 1 kcal pro Klimmzug, 0,3 kcal pro Sit-up, 0,06 kcal pro Sekunde Plank.
- Zählsperre 600 ms, damit Tipp und Sensor nicht doppelt zählen.
- Erinnerung: Standard 18:00 täglich, entfällt, wenn heute schon trainiert wurde.
- Daten nur lokal (files/sessions.json, Pegel in SharedPreferences "plans").
- Alte Trainings ohne Zeitstempel: FIT schätzt 2 s pro Wiederholung und 60 s Pause.
- Zielanzeige pro Tag = ceil(Rest / verbleibende Tage inkl. heute).
- Planvorschlag aus Ziel: geschätzter Zuwachs des Maximums pro Woche bei 3 Trainingstagen 10 % (Max < 15), 8 % (< 30), 6 % (< 50), sonst 4 %, mindestens +1 pro Woche; Klimmzüge × 0,75; 1-2 Tage × 0,7, 4 Tage × 1,1, 5+ Tage × 1,2. Höchstens 26 Wochen pro Plan. Max-Checks im Plan korrigieren die Schätzung.
- Trainingstage „X pro Woche/Monat“: gleichmäßig verteilt, nach einem Trainingstag Ruhetag, solange die restlichen Tage reichen. Gezählt werden Tage mit Session oder Max-Check (nicht Freies Set).
