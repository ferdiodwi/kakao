package id.ac.cocoavision.domain

import id.ac.cocoavision.data.surveyCsv
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class HarvestDefaultsTest {
    @Test fun defaultCapacityPreservesTheDailyReferenceWithAnExplicitTimeAssumption() {
        val parameters = HarvestDefaults.parameters()
        assertNull(parameters.validate())
        assertEquals(187.5, parameters.productivity, 0.0)
        assertEquals(8.0, parameters.hoursPerDay, 0.0)
        assertEquals(1, parameters.targetDays)
        assertEquals(1500, parameters.productivityReference?.podsPerPersonDay)
        assertEquals(8.0, parameters.productivityReference!!.assumedHoursPerDay, 0.0)
        assertEquals(0, parameters.workersFor(0))
        assertEquals(1, parameters.workersFor(1500))
        assertEquals(2, parameters.workersFor(1501))
    }

    @Test fun changingAvailableTimeDoesNotSilentlyChangeTheHourlyReference() {
        val shorterDay = HarvestDefaults.parameters().copy(hoursPerDay = 4.0)
        assertNull(shorterDay.validate())
        assertEquals(1, shorterDay.workersFor(750))
        assertEquals(2, shorterDay.workersFor(751))
        val moreDays = HarvestDefaults.parameters().copy(targetDays = 3)
        assertEquals(1, moreDays.workersFor(4500))
        assertEquals(2, moreDays.workersFor(4501))
    }

    @Test fun valuesThatDisagreeWithTheirCitationCannotBeUsedForAnEstimate() {
        val mismatched = HarvestDefaults.parameters().copy(productivity = 100.0)
        assertNotNull(mismatched.validate())
        assertThrows(IllegalArgumentException::class.java) { mismatched.workersFor(1000) }
        assertNull(mismatched.copy(productivityReference = null).validate())
    }

    @Test fun referenceAndConversionAssumptionsAreSavedWithTheObservation() {
        val item = Observation("test", "Kebun", "Blok", 3, HarvestDefaults.parameters(), 1, 1)
        val restored = Json.decodeFromString<Observation>(Json.encodeToString(item))
        assertEquals(item, restored)
        assertEquals(HarvestDefaults.SOURCE_URL, restored.parameters.productivityReference?.url)
        val csv = surveyCsv(restored)
        assertTrue(csv.contains("\"Q_buah_per_jam\",\"187.5\""))
        assertTrue(csv.contains("\"acuan_buah_per_orang_per_hari\",\"1500\""))
        assertTrue(csv.contains("\"asumsi_jam_untuk_konversi_Q\",\"8.0\""))
        assertTrue(csv.contains(HarvestDefaults.SOURCE_URL))
        assertTrue(csv.contains("bukan rata-rata mayoritas"))
    }

    @Test fun olderObservationsKeepTheirOriginalValuesAndDoNotGainALiteratureCitation() {
        val parameters = Json.decodeFromString<HarvestParameters>("""{"productivity":30.0,"hoursPerDay":5.0,"targetDays":2}""")
        assertEquals(HarvestParameters(30.0, 5.0, 2), parameters)
        assertNull(parameters.productivityReference)
        val oldObservation = Observation("old", "Kebun", "Blok", 1, parameters, 1, 1)
        val csv = surveyCsv(oldObservation)
        assertTrue(csv.contains("\"Q_buah_per_jam\",\"30.0\""))
        assertFalse(csv.contains(HarvestDefaults.SOURCE_URL))
    }
}
