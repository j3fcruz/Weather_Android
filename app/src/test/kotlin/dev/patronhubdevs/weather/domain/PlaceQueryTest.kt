package dev.patronhubdevs.weather.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceQueryTest {
    // Shaped like Open-Meteo geocoding hits (admin1 = region, admin2 = province).
    private val santaRosaLaguna = GeoHit("Santa Rosa", 14.3122, 121.1114, listOf("Calabarzon", "Laguna"), "Philippines", "PH", 414_000.0)
    private val santaRosaNE = GeoHit("Santa Rosa", 15.4286, 121.0147, listOf("Central Luzon", "Nueva Ecija"), "Philippines", "PH", 70_000.0)
    private val santaRosaCA = GeoHit("Santa Rosa", 38.4405, -122.7141, listOf("California", "Sonoma"), "United States", "US", 178_000.0)
    private val santaRosaAR = GeoHit("Santa Rosa", -36.6203, -64.2905, listOf("La Pampa"), "Argentina", "AR", 107_000.0)
    private val allHits = listOf(santaRosaCA, santaRosaAR, santaRosaNE, santaRosaLaguna)

    @Test fun abbreviationsAreExpanded() {
        assertEquals("Santa Rosa", PlaceQuery.expand("Sta Rosa"))
        assertEquals("Santa Rosa", PlaceQuery.expand("Sta. Rosa"))
        assertEquals("Santo Tomas", PlaceQuery.expand("sto tomas"))
        assertEquals("General Trias", PlaceQuery.expand("Gen. Trias"))
        assertEquals("Cebu", PlaceQuery.expand("Cebu"))
        assertEquals("Stanley", PlaceQuery.expand("Stanley"))     // only whole-word abbreviations
    }

    @Test fun commaSeparatedQueryKeepsPlaceAndQualifiers() {
        val first = PlaceQuery.candidates("Sta rosa , Laguna, Philippines").first()
        assertEquals("Santa Rosa", first.name)
        assertEquals(listOf("Laguna", "Philippines"), first.qualifiers)
    }

    @Test fun spaceSeparatedQueryFallsBackToShorterNames() {
        val c = PlaceQuery.candidates("sta. rosa laguna philippines")
        assertEquals("Santa Rosa Laguna Philippines", c.first().name)
        val shorter = c.firstOrNull { it.name == "Santa Rosa" }
        assertNotNull(shorter)
        assertEquals(listOf("laguna", "philippines"), shorter!!.qualifiers)
    }

    @Test fun emptyAndTooShortQueriesProduceNoAttempts() {
        assertTrue(PlaceQuery.candidates("   ").isEmpty())
        assertTrue(PlaceQuery.candidates(" , ").isEmpty())
        assertTrue(PlaceQuery.candidates("a").isEmpty())
    }

    @Test fun countryIsRecognisedForServerSideFiltering() {
        assertEquals("PH", PlaceQuery.countryCode(listOf("Laguna", "Philippines")))
        assertEquals("US", PlaceQuery.countryCode(listOf("california", "USA")))
        assertNull(PlaceQuery.countryCode(listOf("Laguna")))
        assertNull(PlaceQuery.countryCode(listOf("Philippines", "Argentina")))   // ambiguous
    }

    @Test fun provinceAndCountryNarrowTheResults() {
        val r = PlaceQuery.rank(allHits, "Santa Rosa", listOf("Laguna", "Philippines"))
        assertEquals(1, r.size)
        assertEquals("Laguna, Calabarzon, Philippines", r.single().subtitle)
    }

    @Test fun countryOnlyKeepsAllPhilippineMatchesLargestFirst() {
        val r = PlaceQuery.rank(allHits, "Santa Rosa", listOf("Philippines"))
        assertEquals(listOf("Laguna, Calabarzon, Philippines", "Nueva Ecija, Central Luzon, Philippines"), r.map { it.subtitle })
    }

    @Test fun provinceMatchIgnoresWordsLikeProvinceAndCity() {
        val r = PlaceQuery.rank(allHits, "Santa Rosa", listOf("Laguna Province"))
        assertEquals(1, r.size)
    }

    @Test fun mistypedQualifierStillShowsResultsInsteadOfNothing() {
        val r = PlaceQuery.rank(allHits, "Santa Rosa", listOf("Lagunaa"))
        assertEquals(4, r.size)
        assertEquals("Santa Rosa", r.first().name)
        assertEquals("Laguna, Calabarzon, Philippines", r.first().subtitle)   // most populous first
    }

    @Test fun noQualifiersRanksByPopulation() {
        val r = PlaceQuery.rank(allHits, "Santa Rosa", emptyList())
        assertEquals(4, r.size)
        assertEquals("Laguna, Calabarzon, Philippines", r[0].subtitle)       // 414k
        assertEquals("Sonoma, California, United States", r[1].subtitle)     // 178k
    }

    @Test fun diacriticsAndCaseAreIgnoredWhenMatching() {
        val munoz = GeoHit("Muñoz", 15.7, 120.9, listOf("Central Luzon", "Nueva Ecija"), "Philippines", "PH", 80_000.0)
        assertEquals(1, PlaceQuery.rank(listOf(munoz, santaRosaCA), "munoz", listOf("NUEVA ECIJA")).size)
        assertEquals("munoz nueva ecija", PlaceQuery.normalize("Muñoz, Nueva-Ecija"))
    }

    @Test fun subtitleDoesNotRepeatThePlaceName() {
        val laguna = GeoHit("Laguna", 14.2, 121.3, listOf("Calabarzon", "Laguna"), "Philippines", "PH", null)
        assertEquals("Calabarzon, Philippines", PlaceQuery.subtitle(laguna))
    }

    @Test fun duplicateHitsAreCollapsed() {
        val r = PlaceQuery.rank(listOf(santaRosaLaguna, santaRosaLaguna.copy()), "Santa Rosa", emptyList())
        assertEquals(1, r.size)
    }
}
