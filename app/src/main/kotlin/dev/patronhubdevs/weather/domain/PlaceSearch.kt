package dev.patronhubdevs.weather.domain

import java.text.Normalizer
import java.util.Locale

/** One raw geocoder hit, independent of the network DTO. [admins] is ordered broadest → narrowest (admin1..admin4). */
data class GeoHit(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val admins: List<String>,
    val country: String?,
    val countryCode: String?,
    val population: Double?,
)

/**
 * Turns what people actually type ("Sta. Rosa, Laguna, Philippines", "sto tomas batangas", "gen trias cavite")
 * into queries the geocoder understands (it matches ONE place name), then ranks the hits using the
 * province / region / country the user typed. Pure logic, unit-tested.
 */
object PlaceQuery {
    data class Parsed(val name: String, val qualifiers: List<String>)

    private val abbreviations = mapOf("sta" to "Santa", "sto" to "Santo", "gen" to "General", "pres" to "President")
    private val noise = setOf("province", "prov", "city", "of", "municipality", "the", "and")
    private const val MAX_ATTEMPTS = 5

    fun normalize(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    /** "Sta. Rosa" → "Santa Rosa", "Gen Trias" → "General Trias". Other words are untouched. */
    fun expand(name: String): String =
        name.split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ") { w ->
            abbreviations[w.trimEnd('.').lowercase(Locale.ROOT)]
                ?: if (w == w.lowercase(Locale.ROOT)) w.replaceFirstChar { it.titlecase(Locale.ROOT) } else w
        }

    /**
     * Ordered query attempts. With commas the first part is the place and the rest are qualifiers
     * ("Sta Rosa, Laguna, Philippines"). Without commas, trailing words are progressively treated
     * as qualifiers ("Sta Rosa Laguna" → "Santa Rosa Laguna", then "Santa Rosa" + ["Laguna"]).
     */
    fun candidates(raw: String): List<Parsed> {
        val parts = raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (parts.isEmpty()) return emptyList()
        val out = LinkedHashMap<String, Parsed>()
        fun add(name: String, quals: List<String>) {
            val n = name.trim()
            if (n.length >= 2) out.putIfAbsent(normalize(n) + "|" + quals.joinToString("|"), Parsed(n, quals))
        }
        if (parts.size >= 2) {
            val q = parts.drop(1)
            add(expand(parts[0]), q)
            add(parts[0], q)
        } else {
            val words = parts[0].split(Regex("\\s+")).filter { it.isNotEmpty() }
            for (k in words.size downTo 1) {
                add(expand(words.take(k).joinToString(" ")), words.drop(k))
                if (out.size >= MAX_ATTEMPTS) break
            }
        }
        return out.values.take(MAX_ATTEMPTS)
    }

    private val countryByName: Map<String, String> by lazy {
        val map = HashMap<String, String>()
        for (code in Locale.getISOCountries()) {
            val n = normalize(Locale("", code).getDisplayCountry(Locale.ENGLISH))
            if (n.isNotBlank()) map[n] = code
        }
        map["usa"] = "US"; map["united states of america"] = "US"; map["uk"] = "GB"; map["england"] = "GB"
        map
    }

    /** ISO country code when exactly one qualifier names a country (lets the server filter instead of us). */
    fun countryCode(qualifiers: List<String>): String? =
        qualifiers.mapNotNull { countryByName[normalize(it)] }.distinct().singleOrNull()

    private fun qualifierPhrases(qualifiers: List<String>): List<String> =
        qualifiers.map { q -> normalize(q).split(' ').filter { it.isNotEmpty() && it !in noise }.joinToString(" ") }
            .filter { it.isNotBlank() }

    /** Most specific first: "Laguna, Calabarzon, Philippines". */
    fun subtitle(h: GeoHit): String? {
        val seen = mutableSetOf(normalize(h.name))
        val parts = (h.admins.reversed() + listOfNotNull(h.country)).filter { it.isNotBlank() && seen.add(normalize(it)) }
        return parts.joinToString(", ").ifBlank { null }
    }

    /**
     * Keeps hits that match every typed qualifier when there are any (otherwise falls back to all hits,
     * so a mistyped province never produces an empty list), best match first, then exact name, then population.
     */
    fun rank(hits: List<GeoHit>, name: String, qualifiers: List<String>, limit: Int = 25): List<PlaceSearchResult> {
        val quals = qualifierPhrases(qualifiers)
        val wanted = normalize(name)
        fun haystack(h: GeoHit) = normalize((h.admins + listOfNotNull(h.country, h.countryCode)).joinToString(" | "))
        val scored = hits.map { h -> val hay = haystack(h); Triple(h, quals.count { hay.contains(it) }, normalize(h.name) == wanted) }
        val fullMatches = scored.filter { it.second == quals.size }
        val pool = if (quals.isNotEmpty() && fullMatches.isNotEmpty()) fullMatches else scored
        return pool
            .sortedWith(compareByDescending<Triple<GeoHit, Int, Boolean>> { it.second }.thenByDescending { it.third }.thenByDescending { it.first.population ?: 0.0 })
            .map { it.first }
            .distinctBy { "${it.name}|${"%.2f".format(Locale.ROOT, it.latitude)}|${"%.2f".format(Locale.ROOT, it.longitude)}" }
            .take(limit)
            .map { PlaceSearchResult(it.name, subtitle(it), it.latitude, it.longitude) }
    }
}
