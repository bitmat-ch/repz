# Changelog

Alle nennenswerten Änderungen an repz. Neueste Version zuerst.
Ein Abschnitt `## [x.y.z]` ist zugleich der Text des GitHub-Release, wenn der Tag `vx.y.z` gepusht wird.

## [Unreleased]

## [1.1.0] – Sicherung und aufgeräumte Einstellungen

**Kurz gesagt:** Mit 1.1.0 kannst du deine Trainings, Pläne und Einstellungen in einer Datei sichern und auf einem neuen Handy wiederherstellen. Die Einstellungen sind neu geordnet, eine Anleitung ist eingebaut, und das geführte Tempo zeigt dir jetzt mit einer Fläche, wo du gerade sein sollst.

### Neu: Sicherung
- Einstellungen › Sicherung speichert Trainings, Level, Pläne, Ziele, Erinnerung und Einstellungen in einer Datei, zum Beispiel in einem Cloud-Ordner.
- Wiederherstellen ersetzt alles, was gerade in repz gespeichert ist. repz fragt vorher nach.
- Die Sensor-Kalibrierung und der Export-Ordner gelten nur für ein Handy und sind nicht in der Datei. Auf einem neuen Handy stellst du beides neu ein.
- Vor dem Löschen von Daten bietet repz eine Sicherung an. Es warnt auch, wenn der nächste automatische Export die CSV-Dateien im Export-Ordner überschreiben würde.

### Neu: Anleitung und Über repz
- Einstellungen › Anleitung erklärt alles vom Schnellstart bis zu Lösungen, wenn etwas nicht klappt.
- Einstellungen › Über repz zeigt Version, Neuerungen, Datenschutz und Lizenzen. Dort kannst du auch Fehler melden.

### Einstellungen
- Eine kurze Übersicht zeigt alle aktuellen Werte. Die Details stehen auf eigenen Seiten für Session, jede Übung und Export.
- Töne sind getrennt schaltbar (Einstellungen › Session): der Ton bei jeder Wiederholung und Signale wie Pausenende oder Set-Ziel.
- Die Zählsperre steht jetzt unter Einstellungen › Session, weil sie auch für Nasentipp und Sit-ups gilt.
- Die Export-Formate wählst du nur noch einmal, für den Export von Hand und den automatischen. Schlägt der automatische Export fehl, siehst du das schon in der Übersicht.

### Training
- Geführtes Tempo: Eine Fläche steigt und sinkt im Tempo mit. Dazu kommen 3 Sekunden Vorlauf, ein kurzer Ton pro Sekunde und die Restsekunden jeder Phase. Das Tempo bleibt über das ganze Set genau.
- Sit-ups: Am Ende eines Sets zieht repz nichts mehr automatisch ab. Hat das Weglegen des Handys mitgezählt, korrigierst du die Zahl in der Pause oder vor dem Speichern mit −1 / +1.
- Erinnerung: Hat dein Plan Trainingstage, richtet sie sich nur noch danach. Deine eigenen Wochentage gelten nur noch bei Plänen ohne Trainingstage. Bisher mussten beide passen, sonst kam keine Erinnerung.

### Behoben
- Liegestütze: Bei langsamen Wiederholungen konnten Näherungssensor und Nase dasselbe Absenken doppelt zählen.
- Auf Handys ohne Näherungssensor zählt der Nasentipp jetzt auch dann, wenn „Nur Näherungssensor“ gewählt war.

### Gut zu wissen
- Update: einfach über die alte Version installieren, deine Trainings, Pläne und Einstellungen bleiben erhalten.
- repz ist jetzt auf Android 17 ausgerichtet und läuft weiterhin ab Android 8. Auf Tablets und Foldables bleibt ein laufendes Training beim Drehen erhalten.
- Unter der Haube ist die App komplett auf Kotlin umgestellt.

## [1.0.0] – Vier Übungen

**Kurz gesagt:** Mit 1.0.0 kann repz neben Liegestützen und Klimmzügen auch Sit-ups und Planks. Beide haben alles, was du schon kennst: Sessions, Freies Set, Max-Check, Level, eigene Pläne, Ziele, Logbuch und Export. Die Übung wählst du auf der Startseite in einer eigenen Zeile.

### Neu: Sit-ups
- repz zählt über die Bewegung: Handy flach an die Brust, Bildschirm nach außen, kurz ruhig liegen bis zum Ton. Jede Wiederholung zählt, sobald du wieder liegst.
- Handy weglegen oder vom Boden aufheben zählt in der Regel nicht mit. Stimmt die Zahl trotzdem nicht, korrigierst du sie mit −1 / +1.
- Lieber selbst zählen? Einstellungen › Sit-ups zählen per › Von Hand pro Set.

### Neu: Planks
- Gemessen wird die gehaltene Zeit. Vor jedem Set läuft ein Countdown von 5 Sekunden. Töne kommen beim Start, zur Hälfte, in den letzten 3 Sekunden und beim Ziel.
- Tippen auf die große Fläche beendet das Set früher, danach mit −5 s / +5 s korrigierbar. Kommt ein Anruf, bleibt die gehaltene Zeit erhalten.
- Auf Wunsch ein Ton jede Sekunde, z. B. um die Beine abwechselnd zu heben (Einstellungen › Planks, standardmäßig aus).
- Ziele gibst du in Minuten ein, das Logbuch zeigt ebenfalls Minuten.

### Geändert
- Beide CSV-Exporte haben neu die letzte Spalte „Einheit“ (Wdh. oder s). Wichtig, falls du die Dateien weiterverarbeitest.

### Behoben
- Die Balken im Logbuch sind auch bei kleinen Werten gut sichtbar, z. B. bei wenigen Klimmzügen.
- Die Monats-Heatmap im Logbuch rechnete Kalorien bei Klimmzügen mit dem Wert für Liegestütze.

### Gut zu wissen
- Update: einfach über die alte Version installieren, deine Trainings, Pläne und Einstellungen bleiben erhalten.
- Level und Kalorien für Sit-ups und Planks sowie die Winkel der Sit-up-Erkennung sind Schätzungen (Details im README). Rückmeldungen sind willkommen.

## [0.6.0] – Trainingspläne

**Kurz gesagt:** 0.6.0 bringt Trainingspläne. Bis 0.5.0 ging es nur Level für Level nach oben. Jetzt kannst du dir einen Plan auf ein Ziel hin berechnen lassen, mit festen Trainingstagen und Max-Checks, die den Plan unterwegs an deine Form anpassen.

### Trainingspläne
- Die eingebauten Level 1 bis 8 bleiben, jetzt als Plan „Standard-Level“. Daneben kannst du beliebig viele eigene Pläne anlegen, bearbeiten, aktivieren und löschen (Startseite › Plan › Pläne).
- Die Startseite zeigt den aktiven Plan, die nächste Session und ob heute Trainings- oder Ruhetag ist.

### Plan aus deinem Ziel
- Du gibst dein aktuelles Maximum und dein Ziel (Wiederholungen am Stück) ein. repz schätzt, wie viele Wochen du brauchst (höchstens 26), und berechnet die Sessions Woche für Woche.
- Trainingsart wählbar: gemischt (Stufen, Volumen, Pyramide und Kraft im Wechsel, empfohlen) oder nur eine dieser Vorlagen.
- Jede 4. Woche ist leichter und hat einen Max-Check. Am Ende steht ein Max-Check auf dein Ziel.

### Max-Checks passen den Plan an
- Ein Max-Check im Plan misst dein Maximum und passt die restlichen Einheiten daran an (zwischen 80 % und 125 %). Liegst du im Plan, bleibt alles gleich.
- Ziel erreicht oder Plan fertig: repz sagt es dir und schlägt einen neuen Plan ab deinem neuen Maximum vor.

### Trainingstage
- Pro Plan wählbar, auch für Standard-Level: feste Wochentage, X Tage pro Woche, X Tage pro Monat oder frei.
- Die Woche auf der Startseite markiert geplante Tage. Die tägliche Erinnerung kommt nur noch an Trainingstagen.

### Pläne von Hand anpassen
- Jede Einheit einzeln änderbar: Sets, Pause, Woche, letztes Set offen. Sessions und Max-Checks lassen sich hinzufügen und löschen.
- Option „Einheit wiederholen, wenn nicht alle Ziele erreicht“.
- Änderst du nachträglich Maximum, Ziel, Art oder Trainingstage, rechnet repz beim Speichern neu (wenn du Einheiten von Hand geändert hast, erst nach Rückfrage).

### Kleineres
- Logbuch und CSV-Export zeigen, aus welchem Level oder welcher Plan-Einheit eine Session stammt, auch wenn der Plan inzwischen gelöscht ist.
- Rückfrage, bevor der Fortschritt in einem Plan zurückgesetzt wird.
- Neu im Repo: MIT-Lizenz und README mit Logo.

### Woher die Zahlen kommen
Die Faustregeln stammen aus hundredpushups.com, StrongFirst, dem USMC Pull-up Guide, dem Armstrong-Programm und Kikuchi & Nakazato 2017 (PMC5812864). Der Zuwachs pro Woche ist eine Schätzung (Details im README), die Max-Checks korrigieren sie unterwegs.

## [0.5.0] – Design „Nachtlauf“

- Eigenes Design: dunkel mit Mint-Akzent (#3DDC97), heller Modus; Erscheinungsbild in den Einstellungen (wie System / Dunkel / Hell). Farben und Helfer in `Ui.java` (`Ui.init(this)` vor `super.onCreate`).
- Titelschrift Sora (assets/fonts, SIL OFL), App-Name „repz“, neues Icon.
- Begriffe: Session (Training), Freies Set (Praxis), Logbuch (Statistik), Level x.y · Basis/Plus/Max (Niveau/Pegel), Set (Satz), Peak (Rekord), Max-Check (Maximaltest), Push/Pull.
- Startseite: Ring „heute“, Peak/Ø/Gesamt, Ziele, Wochenbalken, „Session starten“, Kacheln.
- Zählen: große Tippfläche (`CounterPadView`) von der Set-Leiste bis unten; die ganze Zone über der Zahl zählt mit.
- Logbuch: Monats-Heatmap, Balken nach Sets, Tag antippen = Tagesdetails (`stats/DayActivity`: Sets mit Ziel, Zeiten pro Set, Dauer).

## [0.4.0]

- Zweisprachig: Deutsch/Englisch (Einstellungen > Sprache, Standard = Systemsprache). Texte über L.t("de","en").
- Ziele: Monats- und Jahresziel je Übung (Tipp auf das Zielfeld der Startseite), Anzeige "noch X pro Tag" inkl. heute, Vorsprung/Rückstand.
- Metriken: Zeitstempel je Wiederholung, Satzbeginn/-ende, Sessiondauer; Statistik zeigt Trainingszeit Monat/Jahr/gesamt und Sekunden pro Wiederholung.
- Export: Trainings-CSV, Detail-CSV (eine Zeile pro Wiederholung), FIT-Dateien für Strava/Garmin. GPX passt nicht (reines GPS-Format); FIT trägt Sätze (set-Message, Kategorie push_up/pull_up) ohne GPS. Strava: Upload über strava.com/upload/select.
- Automatischer Export in einen wählbaren Ordner (Storage Access Framework) nach jedem Training.
- Geführter Modus (Tempo unten-Pause-oben-Pause in s, Ton-Signale), Expert-Parameter pro Pegel. Vorgaben nach Wilk et al. 2021 (PMC8310485): Niveau 1-3 3-1-1-0, 4-6 2-0-1-0, 7-8 1-0-1-0, Klimmzüge 2-0-1-1.
- Sensor-Kalibrierung: Fern/Nah messen -> Schwelle in der Mitte, Zählsperre 200-1500 ms. Viele Handys liefern nur 0/5 cm (binär), dann bringt die Schwelle nichts, die Sperre schon.
- Daten zurücksetzen: nur Trainings oder alles (zweistufige Bestätigung).
- build.sh bricht bei javac-Fehlern ab.

## [0.3.0]

- Maximaltest auf der Startseite (je Übung): ein Satz so viele wie möglich, wird als Session "TEST" gespeichert.
- Empfehlung (data/Recommender.java): Einstiegspegel x-1 mit dem meisten Volumen, dessen größter Satz <= 70 % des Maximums ist. Alternativ eigener Pegel mit vorbelegtem Maximum.

## [0.2.3]

- CSV-Export (Einstellungen -> Als CSV exportieren): eine Zeile pro Training, Spalten Datum;Uhrzeit;Übung;Art;Pegel;Gesamt;Ziel gesamt;Ziel erreicht;Satz 1..n;Ziel Satz 1..n. Trennzeichen ";", UTF-8 mit BOM.
- Freies Training mit mehreren Sätzen ("Neuer Satz"). Rekord im freien Training = meiste Wiederholungen in einem Satz.

## [0.2.0]

- Übungen: Liegestütze (Zählen per Nasentipp/Näherungssensor) und Klimmzüge (Wiederholungen pro Satz von Hand eintragen).
- Liegestütz-Niveaus 1-1 bis 8-3 (Einfacher/Normal/Hart) mit den echten Werten der alten App. Pause: x-1 60 s, x-2 90 s, x-3 120 s.
- Aufstieg nach erfülltem Training: gleiche Schwierigkeit, nächste Stufe (x-1 -> x-2 -> x-3 -> (x+1)-1).
- Jeder Pegel ist bearbeitbar (Sätze, Wiederholungen, Pause, letzter Satz offen); eigene Pegel mit Vorlagen aus dem Maximaltest (data/Presets.java).
- Statistik je Übung: Monats- und Jahresansicht, Monats- und Jahressumme, Balken nach Sätzen eingefärbt.
