package app.liegestuetze

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import app.liegestuetze.data.Exercise
import app.liegestuetze.data.Program
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Settings

/** Liste der Trainingspläne: Standard-Level und eigene Pläne. Tippen = aktivieren, ✎ = bearbeiten. */
class ProgramActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var list: LinearLayout

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settings = Settings(this)
        list = vertical()
        val content = vertical().apply {
            pad(20, 4, 20, 20)
            addView(label(L.t("Tippen = aktivieren · ✎ = bearbeiten", "Tap = activate · ✎ = edit"), 13, Ui.MUTED))
            addView(list, fillWidth(0, 10))
            addView(primary(L.t("Plan aus Ziel vorschlagen", "Suggest a plan from a goal")).onClick { edit(null) }, fillWidth(56, 18))
            addView(label(L.t("Gib dein aktuelles Maximum und dein Ziel (am Stück) an. Die App rechnet Wochen, Sets und Pausen aus und passt den Plan nach jedem Max-Check an.",
                "Enter your current max and your goal (in a row). The app works out weeks, sets and rest and adapts the plan after every max check."), 13, Ui.MUTED),
                fillWidth(0, 8))
        }
        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(L.t("Trainingspläne", "Training plans")).apply {
                addView(label(L.t("+ Neu", "+ New"), 18, Ui.ACCENT_TEXT, true).apply { pad(12, 4, 0, 4) }.onClick { edit(null) })
            })
            addView(ScrollView(context).apply { addView(content) }, params(MATCH, 0, 1f))
        })
    }

    /** null = neuer Plan. */
    private fun edit(prog: Program?) = startActivity(Intent(this, ProgramEditActivity::class.java).apply {
        if (prog != null) putExtra(ProgramEditActivity.EXTRA_ID, prog.id)
    })

    override fun onResume() {
        super.onResume()
        list.removeAllViews()
        val ps = ProgramStore.get(this)
        val ex = settings.exercise()
        val active = ps.active(ex).id
        for (prog in ps.all(ex)) list.addView(row(ps, ex, prog, prog.id == active), fillWidth(0, 8))
    }

    private fun row(ps: ProgramStore, ex: String, prog: Program, sel: Boolean): LinearLayout = horizontal().apply {
        val fg = if (sel) Ui.ON_ACCENT else Ui.TEXT
        background = rounded(if (sel) Ui.ACCENT else Ui.SURFACE, 18)
        pad(16, 14, 4, 14)
        val info = if (prog.standard()) {
            L.t("8 Level × 3 Stufen, steigt nach jeder geschafften Session", "8 levels × 3 steps, moves up after each completed session")
        } else {
            "${prog.weeks()}" + L.t(" Wochen · ", " weeks · ") + prog.steps.size + L.t(" Einheiten", " units") +
                (if (prog.goal > 0) L.t(" · Ziel ", " · goal ") + Exercise.value(ex, prog.goal) else "") +
                "\n" + Programs.progressText(context, prog)
        }
        addView(vertical().apply {
            addView(label(prog.name + if (sel) "  ✓" else "", 17, fg, true))
            addView(label(info + "\n" + L.t("Trainingstage: ", "Training days: ") + prog.schedule.describe(), 12, if (sel) Ui.ON_ACCENT else Ui.MUTED), fillWidth(0, 2))
        }, weight())
        addView(label("✎", 22, fg).apply {
            pad(14, 6, 12, 6)
            contentDescription = L.t("Bearbeiten", "Edit")
        }.onClick { edit(prog) })
    }.onClick {
        ps.setActive(ex, prog.id)
        Toast.makeText(this, L.t("Aktiv: ", "Active: ") + prog.name, Toast.LENGTH_SHORT).show()
        finish()
    }
}
