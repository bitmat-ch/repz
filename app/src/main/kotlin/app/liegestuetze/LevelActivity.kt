package app.liegestuetze

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.LinearLayout
import android.widget.ListView
import app.liegestuetze.data.Plan
import app.liegestuetze.data.PlanStore
import app.liegestuetze.data.Program
import app.liegestuetze.data.ProgramStore
import app.liegestuetze.data.Settings
import kotlin.math.max

/** Liste aller Pegel; Tippen wählt, Stift (oder langes Drücken) bearbeitet, "+ Neu" legt einen eigenen an. */
class LevelActivity : Activity() {
    private lateinit var settings: Settings
    private lateinit var ex: String
    private lateinit var list: ListView
    private var plans = emptyList<Plan>()
    private var scrolled = false

    private val adapter = object : BaseAdapter() {
        override fun getCount() = plans.size
        override fun getItem(i: Int) = plans[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, convert: View?, parent: ViewGroup?): View = row(plans[i])
    }

    override fun onCreate(b: Bundle?) {
        Ui.init(this)
        super.onCreate(b)
        settings = Settings(this)
        ex = settings.exercise()

        list = ListView(this)
        list.divider = ColorDrawable(Ui.BG)
        list.dividerHeight = dp(1)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, position, _ ->
            settings.setPlanId(ex, plans[position].id)
            // Ein Level wählen heißt: mit dem Standardplan trainieren.
            ProgramStore.get(this).setActive(ex, Program.STANDARD)
            finish()
        }
        list.setOnItemLongClickListener { _, _, position, _ ->
            edit(plans[position])
            true
        }

        setContentView(vertical().apply {
            setBackgroundColor(Ui.BG)
            addView(topBar(L.t("Level wählen", "Choose level")).apply {
                addView(label(L.t("+ Neu", "+ New"), 18, Ui.ACCENT_TEXT, true).apply { pad(12, 4, 0, 4) }.onClick { edit(null) })
            })
            addView(label(L.t("Tippen = wählen · ✎ = bearbeiten · ≈ = geschätzt", "Tap = choose · ✎ = edit · ≈ = estimated"), 13, Ui.MUTED)
                .apply { pad(16, 6, 16, 6) })
            addView(list, params(MATCH, 0, 1f))
        })
    }

    /** null = neues Level. */
    private fun edit(p: Plan?) = startActivity(Intent(this, PlanEditActivity::class.java).apply {
        if (p != null) putExtra(PlanEditActivity.EXTRA_ID, p.id)
    })

    private fun row(p: Plan): LinearLayout = horizontal().apply {
        val sel = p.id == settings.planId(ex)
        val fg = if (sel) Ui.ON_ACCENT else Ui.TEXT
        pad(16, 12, 4, 12)
        setBackgroundColor(if (sel) Ui.ACCENT else if (p.custom()) Ui.ACCENT_SOFT else Ui.SURFACE)
        val sub = L.t("Pause ", "Rest ") + Plan.restText(p.restSeconds) + " · ${p.targets.size}" + L.t(" Sets", " sets") +
            (if (p.modified) L.t(" · angepasst", " · modified") else "") + (if (p.custom()) L.t(" · eigenes Level", " · own level") else "")
        addView(vertical().apply {
            addView(label(p.name + if (sel) "  ✓" else "", 17, fg, p.custom()))
            addView(label(sub, 12, if (sel) Ui.ON_ACCENT else Ui.MUTED))
        }, weight())
        addView(label((if (p.estimated) "≈ " else "") + p.targetsText(), 16, fg).apply {
            gravity = Gravity.END
            maxWidth = dp(170)
        })
        addView(label("✎", 22, fg).apply {
            pad(14, 6, 12, 6)
            isFocusable = false
        }.onClick { edit(p) })
    }

    override fun onResume() {
        super.onResume()
        plans = PlanStore.get(this).plans(ex)
        adapter.notifyDataSetChanged()
        if (scrolled) return
        scrolled = true
        val current = settings.planId(ex)
        val i = plans.indexOfFirst { it.id == current }
        if (i >= 0) list.setSelection(max(0, i - 2))
    }
}
