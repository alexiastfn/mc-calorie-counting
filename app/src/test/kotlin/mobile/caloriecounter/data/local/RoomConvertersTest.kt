package mobile.caloriecounter.data.local

import mobile.caloriecounter.domain.MealType
import mobile.caloriecounter.domain.SyncState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class RoomConvertersTest {

    private val converters = RoomConverters()

    @Test
    fun `LocalDateTime formats with fixed width so SQL range and substr work`() {
        val midnight = LocalDateTime.of(2026, 11, 15, 0, 0)
        val morning = LocalDateTime.of(2026, 11, 15, 8, 5, 3, 123_000_000)
        val nextDay = LocalDateTime.of(2026, 11, 16, 0, 0)

        val sMidnight = converters.fromLocalDateTime(midnight)!!
        val sMorning = converters.fromLocalDateTime(morning)!!
        val sNextDay = converters.fromLocalDateTime(nextDay)!!

        assertEquals(sMidnight.length, sMorning.length)
        assertTrue(sMidnight < sMorning)
        assertTrue(sMorning < sNextDay)
        assertEquals("2026-11-15", sMorning.substring(0, 10))
        assertEquals(midnight, converters.toLocalDateTime(sMidnight))
        assertEquals(morning, converters.toLocalDateTime(sMorning))
    }

    @Test
    fun `Instant, LocalDate and enums round-trip cleanly`() {
        val instant = Instant.ofEpochMilli(1_794_744_000_123L)
        assertEquals(instant, converters.toInstant(converters.fromInstant(instant)))

        val date = LocalDate.of(2026, 11, 15)
        assertEquals(date, converters.toLocalDate(converters.fromLocalDate(date)))

        MealType.entries.forEach { assertEquals(it, converters.toMealType(converters.fromMealType(it))) }
        SyncState.entries.forEach { assertEquals(it, converters.toSyncState(converters.fromSyncState(it))) }
        FoodSource.entries.forEach { assertEquals(it, converters.toFoodSource(converters.fromFoodSource(it))) }
        RecognitionJobStatus.entries.forEach {
            assertEquals(it, converters.toRecognitionJobStatus(converters.fromRecognitionJobStatus(it)))
        }
    }

    @Test
    fun `null inputs convert to null`() {
        assertNull(converters.fromInstant(null))
        assertNull(converters.toInstant(null))
        assertNull(converters.fromLocalDateTime(null))
        assertNull(converters.toLocalDateTime(null))
        assertNull(converters.fromLocalDate(null))
        assertNull(converters.toLocalDate(null))
    }
}
