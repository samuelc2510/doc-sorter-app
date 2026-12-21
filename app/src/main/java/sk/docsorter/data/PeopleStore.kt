package sk.docsorter.data

import android.content.Context
import sk.docsorter.domain.Person
import sk.docsorter.domain.PersonPlacement

/** Osoby (meno a priezvisko), podľa ktorých sa dokumenty delia do priečinkov. Ukladá sa len lokálne. */
class PeopleStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("people", Context.MODE_PRIVATE)

    var people: List<Person>
        get() = (prefs.getString("list", "") ?: "").lines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size == 2 && p[0].isNotBlank() && p[1].isNotBlank()) Person(p[0].trim(), p[1].trim()) else null
        }
        set(value) = prefs.edit().putString("list", value.joinToString("\n") { "${it.first}\t${it.last}" }).apply()

    var placement: PersonPlacement
        get() = runCatching { PersonPlacement.valueOf(prefs.getString("placement", "END") ?: "END") }
            .getOrDefault(PersonPlacement.END)
        set(value) = prefs.edit().putString("placement", value.name).apply()
}
