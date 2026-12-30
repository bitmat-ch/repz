package app.liegestuetze

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout

/** Anleitung: Themen zum Aufklappen, das erste ist offen. */
class HelpActivity : Activity() {
    private class Topic(val title: String, val paragraphs: List<String>)

    private lateinit var open: BooleanArray

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        val topics = topics()
        open = b?.getBooleanArray(STATE_OPEN) ?: BooleanArray(topics.size) { it == 0 }
        settingsScreen(L.t("Anleitung", "How to use repz"), vertical().apply {
            addView(note(L.t("repz zählt dein Training mit und sagt dir, was als Nächstes dran ist. Tippe ein Thema an.",
                "repz counts your workout and tells you what comes next. Tap a topic.")), fillWidth(0, 12))
            topics.forEachIndexed { i, t -> addView(card(i, t), fillWidth(0, if (i == 0) 16 else 10)) }
        })
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putBooleanArray(STATE_OPEN, open)
    }

    private fun card(i: Int, t: Topic): LinearLayout {
        val sign = label("", 22, Ui.MUTED).apply { importantForAccessibility = LinearLayout.IMPORTANT_FOR_ACCESSIBILITY_NO }
        val head = horizontal().apply {
            minimumHeight = dp(56)
            pad(18, 8, 18, 8)
            addView(label(t.title, 17, Ui.TEXT, true), weight())
            addView(sign)
        }
        val content = vertical().apply {
            pad(18, 0, 18, 16)
            t.paragraphs.forEachIndexed { n, p -> addView(body(p), fillWidth(0, if (n == 0) 0 else 8)) }
        }
        fun show() {
            content.showIf(open[i])
            sign.text = if (open[i]) "−" else "+"
            val state = if (open[i]) L.t("aufgeklappt", "expanded") else L.t("zugeklappt", "collapsed")
            if (Build.VERSION.SDK_INT >= 30) head.stateDescription = state else head.contentDescription = "${t.title}, $state"
        }
        head.onClick {
            open[i] = !open[i]
            show()
        }
        show()
        return vertical().apply {
            background = rounded(Ui.SURFACE, 22)
            addView(head)
            addView(content)
        }
    }

    private fun topics(): List<Topic> = listOf(
        Topic(L.t("Schnellstart", "Quick start"), listOf(
            L.t("1. Wähle oben auf der Startseite die Übung: Push (Liegestütze), Pull (Klimmzüge), Sit-ups oder Planks.",
                "1. Choose the exercise at the top of the home screen: Push (push-ups), Pull (pull-ups), Sit-ups or Planks."),
            L.t("2. Mach einen Max-Check. repz empfiehlt dir danach ein passendes Level.", "2. Do a max check. repz then recommends a suitable level."),
            L.t("3. Tippe auf „Session starten“. Du machst mehrere Sets, dazwischen läuft die Pause von selbst.",
                "3. Tap “Start session”. You do several sets, with timed rests in between."),
            L.t("4. Schaffst du alle Ziele, steigt das Level. Sonst bleibt es gleich.", "4. If you reach all goals, the level goes up. Otherwise it stays the same."),
        )),
        Topic(L.t("Session", "Session"), listOf(
            L.t("Die Leiste oben zeigt das Ziel jedes Sets. Erreichst du es, beginnt die Pause automatisch (abschaltbar unter Einstellungen › Session).",
                "The bar at the top shows the goal of each set. When you reach it, the rest starts automatically (you can turn this off in Settings › Session)."),
            L.t("Beim letzten Set der eingebauten Level gilt: mindestens das Ziel, gern mehr. Beende es mit „Session beenden“.",
                "In the last set of the built-in levels: at least the goal, more is welcome. End it with “Finish session”."),
            L.t("In der Pause verlängerst du mit +15 s oder startest früher mit dem großen Knopf. Kurz vor dem Ende hörst du Töne.",
                "During a rest, add +15 s or start early with the big button. You hear beeps shortly before it ends."),
            L.t("Mit ✕ brichst du ab. repz fragt, ob du das Geschaffte speichern willst.", "✕ stops the session. repz asks whether to save what you did."),
        )),
        Topic(L.t("Liegestütze zählen", "Counting push-ups"), listOf(
            L.t("Leg das Handy unter dein Gesicht auf den Boden. Bei jeder Wiederholung tippst du mit der Nase auf die große Fläche oder kommst nah an den Näherungssensor.",
                "Put the phone on the floor under your face. With each rep, tap the large area with your nose or come close to the proximity sensor."),
            L.t("Der Sensor sitzt meist oben neben der Frontkamera. Unter Einstellungen › Liegestütze wählst du, was zählt, und kalibrierst den Sensor.",
                "The sensor usually sits at the top next to the front camera. In Settings › Push-ups you choose what counts and calibrate the sensor."),
            L.t("Eine Wiederholung zu viel? −1 zieht sie ab.", "One rep too many? −1 removes it."),
        )),
        Topic(L.t("Klimmzüge eintragen", "Entering pull-ups"), listOf(
            L.t("Klimmzüge zählst du selbst. Nach dem Set steht das Ziel schon da: Mit −1 und +1 passt du es an, dann „Set fertig“.",
                "You count pull-ups yourself. After the set the goal is already filled in: adjust it with −1 and +1, then tap “Set done”."),
        )),
        Topic(L.t("Sit-ups zählen", "Counting sit-ups"), listOf(
            L.t("Leg dich hin und halte das Handy an den Rändern flach an die Brust, Bildschirm nach außen. Bleib kurz ruhig, bis der Ton kommt.",
                "Lie down and hold the phone by its edges flat on your chest, screen facing out. Stay still until you hear the beep."),
            L.t("Jede Wiederholung zählt, sobald du wieder liegst. Das Weglegen des Handys kann mitzählen: In der Pause und vor dem Speichern korrigierst du mit −1 und +1.",
                "Each rep counts once you are back down. Putting the phone away may count too: correct it with −1 and +1 during the rest and before saving."),
            L.t("Lieber selbst zählen? Einstellungen › Sit-ups › Von Hand pro Set.", "Prefer to count yourself? Settings › Sit-ups › By hand per set."),
        )),
        Topic("Planks", listOf(
            L.t("Vor jedem Set hast du 5 Sekunden, um in Position zu gehen. Danach läuft die Zeit.", "Before each set you have 5 seconds to get into position. Then the time runs."),
            L.t("Tippen auf die große Fläche beendet das Set. Mit −5 s und +5 s korrigierst du danach. repz misst nur die Zeit, nicht deine Haltung.",
                "Tap the large area to end the set. Correct it afterwards with −5 s and +5 s. repz only measures time, not your form."),
        )),
        Topic(L.t("Level und Trainingspläne", "Levels and training plans"), listOf(
            L.t("Es gibt 8 Level mit je 3 Stufen, zum Beispiel 4.1, und dazu Basis, Plus und Max für leicht bis schwer. Schaffst du alle Ziele, geht es eine Stufe weiter.",
                "There are 8 levels with 3 steps each, for example 4.1, plus Base, Plus and Max from easy to hard. Reach all goals and you move up one step."),
            L.t("Unter Plan › Level wählen suchst du ein Level aus. Mit ✎ änderst du Sets, Pause und Tempo, mit „+ Neu“ legst du ein eigenes an.",
                "Choose a level under Plan › Choose level. Use ✎ to change sets, rest and tempo, and “+ New” to create your own."),
            L.t("Unter Plan › Pläne berechnet repz einen Trainingsplan aus deinem Maximum und deinem Ziel. Dort legst du auch die Trainingstage fest.",
                "Under Plan › Plans, repz creates a training plan from your max and your goal. You also set your training days there."),
        )),
        Topic(L.t("Max-Check und Freies Set", "Max check and open set"), listOf(
            L.t("Max-Check: ein Set, so viele saubere Wiederholungen wie möglich. Bei den Standard-Leveln bekommst du eine Empfehlung, ein eigener Plan passt sich an dein Ergebnis an.",
                "Max check: one set, as many clean reps as possible. With the standard levels you get a recommendation; your own plan adapts to the result."),
            L.t("Freies Set: ohne Vorgabe trainieren. „Neues Set“ beginnt wieder bei 0, „Abschließen“ speichert alles.",
                "Open set: train without targets. “New set” starts again at 0, “Finish” saves everything."),
        )),
        Topic(L.t("Geführtes Tempo", "Guided tempo"), listOf(
            L.t("Eine Fläche steigt und sinkt im Takt, dazu kommen Töne. Einschalten: Knopf „Tempo“ in der Session oder Einstellungen › Session. Bei Planks gibt es kein Tempo.",
                "An area rises and falls in rhythm, with beeps. Turn it on with the “Tempo” button in a session or in Settings › Session. Planks have no tempo."),
            L.t("Das Tempo sind vier Zahlen in Sekunden: runter, unten halten, hoch, oben halten. 2-0-1-0 heißt 2 s runter und 1 s hoch.",
                "The tempo is four numbers in seconds: down, hold at the bottom, up, hold at the top. 2-0-1-0 means 2 s down and 1 s up."),
        )),
        Topic(L.t("Ziele und Logbuch", "Goals and logbook"), listOf(
            L.t("Monats- und Jahresziel setzt du auf der Startseite oder in den Einstellungen der Übung. repz zeigt, wie viel pro Tag noch fehlt.",
                "Set a monthly and yearly goal on the home screen or in the settings of the exercise. repz shows how much is left per day."),
            L.t("Das Logbuch zeigt Monat und Jahr. Tippe einen Tag an, um alle Sets zu sehen.", "The logbook shows month and year. Tap a day to see all sets."),
            L.t("Peak auf der Startseite ist dein bester Tag, im Freien Set dein bestes einzelnes Set.", "Peak on the home screen is your best day; in an open set it is your best single set."),
        )),
        Topic(L.t("Erinnerung", "Reminder"), listOf(
            L.t("Einschalten über das runde Symbol neben dem Zahnrad oder in den Einstellungen. Hat dein Plan Trainingstage, erinnert repz nur an diesen, sonst an den Wochentagen, die du wählst.",
                "Turn it on with the round icon next to the gear or in the settings. If your plan has training days, repz only reminds you on those, otherwise on the weekdays you choose."),
        )),
        Topic(L.t("Export", "Export"), listOf(
            L.t("Unter Einstellungen › Export speicherst du deine Trainings als CSV für Tabellen oder als FIT für Strava, von Hand oder nach jedem Training automatisch.",
                "Under Settings › Export you save your workouts as CSV for spreadsheets or as FIT for Strava, by hand or automatically after every workout."),
        )),
        Topic(L.t("Sicherung und neues Handy", "Backup and new phone"), listOf(
            L.t("Unter Einstellungen › Sicherung speicherst du alles in einer Datei: Trainings, Level, Pläne, Ziele und Einstellungen.",
                "Under Settings › Backup you save everything in one file: workouts, levels, plans, goals and settings."),
            L.t("Neues Handy: Datei übertragen, repz installieren und die Datei unter Einstellungen › Sicherung auswählen. Sie ersetzt alles, was dort schon gespeichert ist.",
                "New phone: transfer the file, install repz and choose the file under Settings › Backup. It replaces everything already stored there."),
            L.t("Danach dort den Sensor neu kalibrieren und den Export-Ordner neu wählen, falls du beides nutzt.",
                "Then calibrate the sensor and choose the export folder again there, if you use them."),
        )),
        Topic(L.t("Wenn etwas nicht klappt", "Troubleshooting"), listOf(
            L.t("Zählt doppelt: Zählsperre erhöhen (Einstellungen › Session).", "Counts twice: raise the lockout (Settings › Session)."),
            L.t("Schnelle Wiederholungen fehlen: Zählsperre senken.", "Fast reps are missed: lower the lockout."),
            L.t("Sensor zählt nicht: kalibrieren (Einstellungen › Liegestütze) oder nur den Nasentipp verwenden.",
                "Sensor does not count: calibrate it (Settings › Push-ups) or use the nose tap only."),
            L.t("Kein Ton: „Ton an“ in der Session und die Töne unter Einstellungen › Session prüfen und die Medienlautstärke des Handys erhöhen.",
                "No sound: check “Sound on” in the session and the sounds in Settings › Session, and turn up the media volume of the phone."),
            L.t("Keine Erinnerung: Benachrichtigungen für repz in den Android-Einstellungen erlauben. Sie kann ein paar Minuten später kommen.",
                "No reminder: allow notifications for repz in the Android settings. It may arrive a few minutes late."),
        )),
    )

    private companion object {
        const val STATE_OPEN = "open"
    }
}
