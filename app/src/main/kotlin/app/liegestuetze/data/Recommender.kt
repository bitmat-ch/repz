package app.liegestuetze.data

/**
 * Empfiehlt nach einem Maximaltest einen eingebauten Pegel.
 * Faustregel (hundredpushups.com, StrongFirst): Trainingssätze liegen bei etwa 50 bis 75 % des Maximums.
 * Gewählt wird darum der Einstiegspegel (Stufe x-1) mit dem meisten Gesamtvolumen,
 * dessen größter Satz höchstens 70 % des Maximums beträgt.
 */
object Recommender {
    const val MAX_SHARE = 0.7

    @JvmStatic
    fun recommend(plans: List<Plan>, max: Int): Plan? {
        val limit = max * MAX_SHARE
        val entry = plans.filter { it.builtin() && it.step == 1 }
        return entry.filter { p -> p.targets.all { it <= limit } }.maxByOrNull { it.total() }
            ?: entry.minByOrNull { it.total() }
    }
}
