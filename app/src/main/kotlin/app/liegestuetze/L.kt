package app.liegestuetze

import android.content.Context
import app.liegestuetze.data.Settings
import java.util.Locale

/** Zweisprachigkeit: L.t("deutsch", "english") liefert den Text in der gewählten Sprache. */
object L {
    private var english = false

    /** Sprache aus den Einstellungen übernehmen ("" = Systemsprache). */
    fun init(c: Context) {
        english = Settings(c).language().ifEmpty { Locale.getDefault().language } != "de"
    }

    fun en(): Boolean = english

    fun t(de: String, en: String): String = if (english) en else de

    fun locale(): Locale = if (english) Locale.ENGLISH else Locale.GERMANY
}
