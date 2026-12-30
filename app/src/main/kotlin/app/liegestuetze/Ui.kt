package app.liegestuetze

import android.annotation.TargetApi
import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.os.Build
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.AdapterView
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.window.OnBackInvokedDispatcher
import app.liegestuetze.data.Settings
import kotlin.math.max

/**
 * Design „Nachtlauf“: Farben und Schrift. Die Farben hängen vom Hell-/Dunkelmodus ab und werden in [init] gesetzt,
 * das jede Activity vor super.onCreate() aufruft. Die Bausteine der Oberflächen stehen darunter als Funktionen.
 */
object Ui {
    var dark = true
        private set

    /** Hintergrund, Karten/Flächen, Trennlinien. */
    var BG = 0
        private set
    var SURFACE = 0
        private set
    var LINE = 0
        private set

    /** Text, Nebentext. */
    var TEXT = 0
        private set
    var MUTED = 0
        private set

    /** Akzent (Flächen), Text auf Akzent, Akzent als Textfarbe, zarte Akzentfläche, Tippfläche, mittlere Heatmap-Stufe. */
    var ACCENT = 0
        private set
    var ON_ACCENT = 0
        private set
    var ACCENT_TEXT = 0
        private set
    var ACCENT_SOFT = 0
        private set
    var PAD = 0
        private set
    var ACCENT_MID = 0
        private set

    /** Ziel verfehlt (orange), Gefahr (rot). */
    var WARN = 0
        private set
    var WARN_SOFT = 0
        private set
    var RED = 0
        private set

    private var regular: Typeface? = null
    private var bold: Typeface? = null

    init {
        palette(true)
    }

    private fun palette(d: Boolean) {
        fun pick(darkColor: Long, lightColor: Long) = (if (d) darkColor else lightColor).toInt()
        dark = d
        BG = pick(0xFF0D1117, 0xFFF4F6F9)
        SURFACE = pick(0xFF161B24, 0xFFFFFFFF)
        LINE = pick(0xFF232A36, 0xFFDDE2EA)
        TEXT = pick(0xFFE8ECF2, 0xFF0D1117)
        MUTED = pick(0xFF8A94A6, 0xFF5A6475)
        ACCENT = pick(0xFF3DDC97, 0xFF3DDC97)
        ON_ACCENT = pick(0xFF06291A, 0xFF06291A)
        ACCENT_TEXT = pick(0xFF3DDC97, 0xFF0B7A4B)
        ACCENT_SOFT = pick(0xFF163B2B, 0xFFD7F6E8)
        PAD = pick(0xFF0B1A14, 0xFFEAFBF3)
        ACCENT_MID = pick(0xFF1F6B4B, 0xFF9BE8C6)
        WARN = pick(0xFFF2A65A, 0xFFB85A10)
        WARN_SOFT = pick(0xFF3A2A17, 0xFFFCE9D6)
        RED = pick(0xFFF26D6D, 0xFFC62828)
    }

    /** Hell/Dunkel aus Einstellung (System/Dunkel/Hell) bestimmen, Theme und Systemleisten setzen. */
    fun init(a: Activity) {
        val night = a.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        palette(when (Settings(a).theme()) {
            Settings.THEME_DARK -> true
            Settings.THEME_SYSTEM -> night == Configuration.UI_MODE_NIGHT_YES
            else -> false
        })
        a.setTheme(if (dark) R.style.Theme_Repz_Dark else R.style.Theme_Repz_Light)
        a.window.decorView.setBackgroundColor(BG)
        systemBars(a.window)
        if (Build.VERSION.SDK_INT >= 35) insets(a)
    }

    /** Leisten in der Hintergrundfarbe, Symbole passend zu hell oder dunkel. */
    @Suppress("DEPRECATION")
    private fun systemBars(w: Window) {
        if (Build.VERSION.SDK_INT >= 35) {
            w.isNavigationBarContrastEnforced = false // Leisten sind durchsichtig, darunter liegt BG
        } else {
            w.statusBarColor = BG
            w.navigationBarColor = BG
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            w.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
        } else {
            w.decorView.systemUiVisibility = if (dark) 0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        }
    }

    /**
     * Ab Android 15 reicht das Fenster unter Leisten, Kamera-Aussparung und Tastatur. Der Inhalt bekommt entsprechende
     * Ränder. Auf Tablets, wo Android das Hochformat ignoriert, bleibt er höchstens [MAX_WIDTH] dp breit.
     */
    @TargetApi(35)
    private fun insets(a: Activity) {
        val content = a.findViewById<View>(android.R.id.content)
        content.setOnApplyWindowInsetsListener { v, insets ->
            val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
            val side = max(0, (a.windowManager.currentWindowMetrics.bounds.width() - a.dp(MAX_WIDTH)) / 2)
            v.setPadding(max(i.left, side), i.top, max(i.right, side), i.bottom)
            WindowInsets.CONSUMED
        }
        content.addOnLayoutChangeListener { v, left, _, right, _, oldLeft, _, oldRight, _ ->
            if (right - left != oldRight - oldLeft) v.post { v.requestApplyInsets() }
        }
    }

    private const val MAX_WIDTH = 640

    /** Titelschrift (Sora); heavy = ExtraBold für Zahlen und Überschriften. */
    fun display(c: Context, heavy: Boolean): Typeface =
        if (heavy) bold ?: sora(c, 800).also { bold = it } else regular ?: sora(c, 600).also { regular = it }

    private fun sora(c: Context, weight: Int): Typeface = try {
        Typeface.Builder(c.assets, "fonts/Sora.ttf").setFontVariationSettings("'wght' $weight").build()
    } catch (e: RuntimeException) {
        null
    } ?: Typeface.DEFAULT_BOLD
}

// Maße

internal const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
internal const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

internal fun Context.dp(v: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

/** Breite, Höhe und Ränder in dp; Breite und Höhe auch [MATCH] oder [WRAP]. */
internal fun Context.params(
    width: Int, height: Int, weight: Float = 0f, left: Int = 0, top: Int = 0, right: Int = 0,
): LinearLayout.LayoutParams {
    fun px(v: Int) = if (v < 0) v else dp(v)
    return LinearLayout.LayoutParams(px(width), px(height), weight).apply { setMargins(dp(left), dp(top), dp(right), 0) }
}

/** Teilt sich die Breite einer Zeile. */
internal fun Context.weight(): LinearLayout.LayoutParams = params(0, WRAP, 1f)

/** Volle Breite, Höhe in dp (0 = nach Inhalt). */
internal fun Context.fillWidth(height: Int, top: Int): LinearLayout.LayoutParams = params(MATCH, if (height > 0) height else WRAP, top = top)

/** Innenabstand in dp. */
internal fun View.pad(left: Int, top: Int, right: Int, bottom: Int) =
    with(context) { setPadding(dp(left), dp(top), dp(right), dp(bottom)) }

// Texte und Knöpfe

internal fun <T : View> T.onClick(action: () -> Unit): T = apply { setOnClickListener { action() } }

internal fun View.showIf(visible: Boolean) {
    visibility = if (visible) View.VISIBLE else View.GONE
}

internal fun Context.label(s: String, sp: Int, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
    text = s
    textSize = sp.toFloat()
    setTextColor(color)
    if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
}

/** Überschrift/Zahl in der Titelschrift. */
internal fun Context.title(s: String, sp: Int, color: Int, heavy: Boolean = true): TextView =
    label(s, sp, color).apply { typeface = Ui.display(context, heavy) }

/** Abschnitt in einem Formular. */
internal fun Context.section(s: String, top: Int = 18): TextView = label(s, 15, Ui.MUTED, true).apply { pad(0, top, 0, 6) }

private fun Context.button(label: String, sp: Int, bg: Int, fg: Int, stroke: Int?): Button = Button(this).apply {
    text = label
    isAllCaps = false
    textSize = sp.toFloat()
    typeface = Ui.display(context, false)
    setTextColor(fg)
    val shape = rounded(bg, 18)
    if (stroke != null) shape.setStroke(dp(1), stroke)
    background = RippleDrawable(ColorStateList.valueOf(if (Ui.dark) 0x33FFFFFF else 0x22000000), shape, null)
    stateListAnimator = null
    minHeight = dp(52)
    pad(16, 0, 16, 0)
}

/** Hauptaktion: Mint-Fläche. */
internal fun Context.primary(label: String, sp: Int = 16): Button = button(label, sp, Ui.ACCENT, Ui.ON_ACCENT, null)

/** Nebenaktion: Fläche mit feiner Linie. */
internal fun Context.secondary(label: String, sp: Int = 16): Button = button(label, sp, Ui.SURFACE, Ui.TEXT, Ui.LINE)

/** Runder Knopf (44 dp) mit kurzem Zeichen, z. B. ‹ oder ✕. */
internal fun Context.roundButton(glyph: String, description: String, sp: Int = 20): TextView = label(glyph, sp, Ui.TEXT).apply {
    gravity = Gravity.CENTER
    background = oval(Ui.SURFACE)
    contentDescription = description
    layoutParams = params(44, 44)
}

/** Kleiner Knopf für − und + neben einem Wert. */
internal fun Context.stepButton(s: String, action: () -> Unit): TextView = label(s, 22, Ui.ON_ACCENT, true).apply {
    gravity = Gravity.CENTER
    background = rounded(Ui.ACCENT, 12)
    layoutParams = params(44, 40)
}.onClick(action)

internal fun Context.input(type: Int): EditText = EditText(this).apply {
    inputType = type
    setTextColor(Ui.TEXT)
    setHintTextColor(Ui.MUTED)
    textSize = 18f
    backgroundTintList = ColorStateList.valueOf(Ui.ACCENT_TEXT)
    isSingleLine = true
}

/** Eingegebene Zahl, 0 bei leerem oder ungültigem Feld. */
internal fun EditText.number(): Int = text.toString().trim().toIntOrNull() ?: 0

internal fun Spinner.onSelected(action: (Int) -> Unit) {
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) = action(position)
        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
}

// Behälter

internal fun Context.vertical(): LinearLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

internal fun Context.horizontal(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}

/**
 * Eigene Aktion für Zurück-Taste und Zurück-Geste. Ab Android 13 kommt sie nur noch hier an, davor über onBackPressed().
 */
internal fun Activity.onBack(action: () -> Unit) {
    if (Build.VERSION.SDK_INT >= 33) onBackInvokedDispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT) { action() }
}

/** Kopfzeile mit rundem Zurück-Knopf und Titel. */
@Suppress("DEPRECATION") // ruft in jeder Android-Version die Zurück-Aktion des Bildschirms auf
internal fun Activity.topBar(text: String): LinearLayout = horizontal().apply {
    pad(16, 16, 16, 8)
    addView(roundButton("‹", L.t("Zurück", "Back"), 26).onClick { onBackPressed() })
    addView(title(text, 22, Ui.TEXT).apply {
        pad(14, 0, 0, 0)
        isSingleLine = true
        ellipsize = TextUtils.TruncateAt.END
    }, weight())
}

/** Karte: Fläche mit runden Ecken und Innenabstand. */
internal fun Context.card(): LinearLayout = vertical().apply {
    background = rounded(Ui.SURFACE, 22)
    pad(18, 18, 18, 18)
}

/** Trennlinie. */
internal fun Context.divider(): View = View(this).apply { setBackgroundColor(Ui.LINE) }

internal fun Context.rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radius).toFloat()
}

internal fun oval(color: Int): GradientDrawable = GradientDrawable().apply {
    shape = GradientDrawable.OVAL
    setColor(color)
}

// Umschalter mit zwei oder mehr Optionen

/** Container für Pillen: Fläche mit runden Ecken. */
internal fun Context.pillGroup(): LinearLayout = horizontal().apply {
    background = rounded(Ui.SURFACE, 22)
    pad(3, 3, 3, 3)
}

internal fun Context.pill(s: String): TextView = label(s, 14, Ui.MUTED, true).apply {
    gravity = Gravity.CENTER
    pad(14, 0, 14, 0)
}

/** Aktive Pille = Mint. */
internal fun TextView.stylePill(active: Boolean) {
    background = context.rounded(if (active) Ui.ACCENT else 0, 20)
    setTextColor(if (active) Ui.ON_ACCENT else Ui.MUTED)
}
