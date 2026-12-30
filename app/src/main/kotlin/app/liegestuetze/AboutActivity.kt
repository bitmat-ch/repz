package app.liegestuetze

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.ScrollView

/** Über repz: Version, Links, Datenschutz, Hinweise und Lizenzen. */
class AboutActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settingsScreen(L.t("Über repz", "About repz"), vertical().apply {
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_launcher_fg)
                background = rounded(Ui.ACCENT, 22)
                importantForAccessibility = ImageView.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, params(88, 88, top = 16).apply { gravity = Gravity.CENTER_HORIZONTAL })
            addView(title("repz", 26, Ui.TEXT).apply { gravity = Gravity.CENTER }, fillWidth(0, 10))
            addView(label("Version ${BuildInfo.VERSION}", 14, Ui.MUTED).apply { gravity = Gravity.CENTER })
            addView(label(L.t("Trainings-Tracker für Liegestütze, Klimmzüge, Sit-ups und Planks. Kostenlos, ohne Werbung und ohne Konto.",
                "Workout tracker for push-ups, pull-ups, sit-ups and planks. Free, without ads or an account."), 15, Ui.TEXT).apply { gravity = Gravity.CENTER },
                fillWidth(0, 10))

            addView(heading("Links"))
            addView(rowGroup(listOf(
                link(L.t("Was ist neu", "What's new"), L.t("Alle Versionen und Downloads", "All versions and downloads"), "$REPO/releases"),
                link(L.t("Fehler melden oder Idee teilen", "Report a problem or share an idea"), L.t("Auf GitHub, mit Konto", "On GitHub, needs an account"), "$REPO/issues"),
                link(L.t("Quellcode", "Source code"), "github.com/bitmat-ch/repz", REPO),
            )))

            addView(heading(L.t("Datenschutz", "Privacy")))
            addView(body(L.t("repz hat keinen Zugriff aufs Internet und sendet keine Daten. Deine Trainings, Pläne und Einstellungen liegen auf diesem Handy.",
                "repz has no internet access and sends no data. Your workouts, plans and settings are stored on this phone.")))
            addView(body(L.t("Ist in Android die Sicherung eingeschaltet, kann Android die App-Daten in deinem Google-Konto sichern. Exporte und Sicherungen landen dort, wo du sie speicherst.",
                "If backup is turned on in Android, Android may back up the app data to your Google account. Exports and backups go where you save them.")), fillWidth(0, 8))
            addView(body(L.t("Berechtigungen: Vibration, Benachrichtigungen für die Erinnerung und Start nach dem Neustart, damit die Erinnerung weiter kommt.",
                "Permissions: vibration, notifications for the reminder, and starting after a reboot so the reminder keeps working.")), fillWidth(0, 8))

            addView(heading(L.t("Gut zu wissen", "Good to know")))
            addView(body(L.t("Kalorien, mit ≈ markierte Level und die Wochen im Trainingsplan sind Schätzungen.",
                "Calories, levels marked with ≈ and the weeks in a training plan are estimates.")))
            addView(body(L.t("repz ersetzt keine ärztliche Beratung. Hör bei Schmerzen oder Schwindel auf und frag bei Beschwerden vorher eine Fachperson.",
                "repz does not replace medical advice. Stop if you feel pain or dizziness, and ask a professional first if you have health issues.")), fillWidth(0, 8))

            addView(heading(L.t("Lizenzen", "Licenses")))
            addView(rowGroup(listOf(
                license("repz", "MIT, © 2026 Jonas Schmid", "licenses/repz-MIT.txt"),
                license(L.t("Schrift Sora", "Sora font"), "SIL Open Font License 1.1", "fonts/Sora-OFL.txt"),
                link("Kotlin", "Apache License 2.0", "https://www.apache.org/licenses/LICENSE-2.0"),
            )))
        })
    }

    private fun link(name: String, value: String, url: String) = SettingsRow(this, name) { open(url) }.apply { value(value) }

    private fun license(name: String, value: String, asset: String) = SettingsRow(this, name) {
        val text = assets.open(asset).bufferedReader().use { it.readText() }
        AlertDialog.Builder(this)
            .setTitle(name)
            .setView(ScrollView(this).apply { addView(label(text, 13, Ui.TEXT).apply { pad(24, 12, 24, 12) }) })
            .setPositiveButton(L.t("Schließen", "Close"), null)
            .show()
    }.apply { value(value) }

    /** Der Browser lädt die Seite, repz selbst braucht dafür keinen Internetzugriff. */
    private fun open(url: String) = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: ActivityNotFoundException) {
        toast(L.t("Kein Browser gefunden: ", "No browser found: ") + url)
    }

    private companion object {
        const val REPO = "https://github.com/bitmat-ch/repz"
    }
}
