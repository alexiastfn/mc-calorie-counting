package mobile.caloriecounter.data.remote.backup

import kotlinx.coroutines.test.runTest
import mobile.caloriecounter.domain.BackupEntry
import mobile.caloriecounter.domain.BackupUnavailableException
import mobile.caloriecounter.domain.MealType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant
import java.time.LocalDateTime

class FirestoreMealBackupApiTest {

    private val baseInstant = Instant.parse("2026-12-01T10:00:00Z")
    private val loggedAt = LocalDateTime.of(2026, 12, 1, 8, 30)

    private fun entry(uuid: String, updatedAt: Instant = baseInstant) = BackupEntry(
        uuid = uuid,
        foodId = "3017620422003",
        grams = 50.0,
        mealType = MealType.BREAKFAST,
        loggedAt = loggedAt,
        updatedAt = updatedAt,
    )

    @Test
    fun `mapper serializes all fields and enforces last write wins`() {
        val doc = FirestoreBackupMapper.toDocument(entry("u-1"))
        assertEquals("u-1", doc[FirestoreBackupMapper.FIELD_UUID])
        assertEquals("3017620422003", doc[FirestoreBackupMapper.FIELD_FOOD_ID])
        assertEquals(50.0, doc[FirestoreBackupMapper.FIELD_GRAMS])
        assertEquals("BREAKFAST", doc[FirestoreBackupMapper.FIELD_MEAL_TYPE])
        assertEquals(loggedAt.toString(), doc[FirestoreBackupMapper.FIELD_LOGGED_AT])
        assertEquals(baseInstant.toEpochMilli(), doc[FirestoreBackupMapper.FIELD_UPDATED_AT])

        assertTrue(FirestoreBackupMapper.shouldOverwrite(null, 1000L))
        assertTrue(FirestoreBackupMapper.shouldOverwrite(1000L, 1000L))
        assertTrue(FirestoreBackupMapper.shouldOverwrite(1000L, 2000L))
        assertFalse(FirestoreBackupMapper.shouldOverwrite(2000L, 1000L))
    }

    @Test
    fun `error classifier separates permanent rejections from transient retries`() {
        assertEquals(
            ErrorDisposition.REJECT,
            FirestoreErrorClassifier.classify(FirestoreOperationException(FirestoreErrorCode.PERMISSION_DENIED)),
        )
        assertEquals(
            ErrorDisposition.REJECT,
            FirestoreErrorClassifier.classify(FirestoreOperationException(FirestoreErrorCode.INVALID_ARGUMENT)),
        )
        assertEquals(
            ErrorDisposition.RETRY,
            FirestoreErrorClassifier.classify(FirestoreOperationException(FirestoreErrorCode.UNAVAILABLE)),
        )
        assertEquals(
            ErrorDisposition.RETRY,
            FirestoreErrorClassifier.classify(FirestoreOperationException(FirestoreErrorCode.DEADLINE_EXCEEDED)),
        )
        assertEquals(ErrorDisposition.RETRY, FirestoreErrorClassifier.classify(IOException("offline")))
        assertTrue(FirestoreErrorClassifier.isNotFound(FirestoreOperationException(FirestoreErrorCode.NOT_FOUND)))
    }

    @Test
    fun `upsert accepts valid entries and rejects permanent errors while continuing`() = runTest {
        val gateway = FakeGateway(
            upsertErrors = mapOf(
                "u-denied" to FirestoreOperationException(FirestoreErrorCode.PERMISSION_DENIED),
                "u-invalid" to FirestoreOperationException(FirestoreErrorCode.INVALID_ARGUMENT),
            ),
        )
        val api = FirestoreMealBackupApi(gateway)

        val result = api.upsert(listOf(entry("u-ok-1"), entry("u-denied"), entry("u-invalid"), entry("u-ok-2")))

        assertEquals(setOf("u-ok-1", "u-ok-2"), result.accepted)
        assertEquals(setOf("u-denied", "u-invalid"), result.rejected)
        assertEquals(1, gateway.authCalls)
        assertEquals(listOf("uid-1:u-ok-1", "uid-1:u-ok-2"), gateway.upserted)
    }

    @Test(expected = BackupUnavailableException::class)
    fun `upsert throws BackupUnavailableException on transient Firestore error`() = runTest {
        val gateway = FakeGateway(
            upsertErrors = mapOf("u-1" to FirestoreOperationException(FirestoreErrorCode.UNAVAILABLE)),
        )
        val api = FirestoreMealBackupApi(gateway)

        api.upsert(listOf(entry("u-1")))
    }

    @Test(expected = BackupUnavailableException::class)
    fun `upsert throws BackupUnavailableException when anonymous sign-in fails`() = runTest {
        val gateway = FakeGateway(authError = IOException("no network"))
        val api = FirestoreMealBackupApi(gateway)

        api.upsert(listOf(entry("u-1")))
    }

    @Test
    fun `delete is idempotent on missing documents and rejects permission errors`() = runTest {
        val gateway = FakeGateway(
            deleteErrors = mapOf(
                "u-missing" to FirestoreOperationException(FirestoreErrorCode.NOT_FOUND),
                "u-denied" to FirestoreOperationException(FirestoreErrorCode.PERMISSION_DENIED),
            ),
        )
        val api = FirestoreMealBackupApi(gateway)

        val result = api.delete(listOf("u-present", "u-missing", "u-denied"))

        assertEquals(setOf("u-present", "u-missing"), result.accepted)
        assertEquals(setOf("u-denied"), result.rejected)
        assertEquals(listOf("uid-1:u-present"), gateway.deleted)
    }

    @Test(expected = BackupUnavailableException::class)
    fun `delete throws BackupUnavailableException on transient Firestore error`() = runTest {
        val gateway = FakeGateway(
            deleteErrors = mapOf("u-1" to FirestoreOperationException(FirestoreErrorCode.DEADLINE_EXCEEDED)),
        )
        val api = FirestoreMealBackupApi(gateway)

        api.delete(listOf("u-1"))
    }

    @Test
    fun `empty upsert and delete skip authentication`() = runTest {
        val gateway = FakeGateway()
        val api = FirestoreMealBackupApi(gateway)

        assertTrue(api.upsert(emptyList()).accepted.isEmpty())
        assertTrue(api.delete(emptyList()).accepted.isEmpty())
        assertEquals(0, gateway.authCalls)
    }

    private class FakeGateway(
        private val uid: String = "uid-1",
        private val authError: Throwable? = null,
        private val upsertErrors: Map<String, Throwable> = emptyMap(),
        private val deleteErrors: Map<String, Throwable> = emptyMap(),
    ) : FirestoreBackupGateway {
        var authCalls = 0
            private set
        val upserted = mutableListOf<String>()
        val deleted = mutableListOf<String>()

        override suspend fun ensureSignedInUid(): String {
            authCalls++
            authError?.let { throw it }
            return uid
        }

        override suspend fun upsertEntry(uid: String, entry: BackupEntry) {
            upsertErrors[entry.uuid]?.let { throw it }
            upserted += "$uid:${entry.uuid}"
        }

        override suspend fun deleteEntry(uid: String, uuid: String) {
            deleteErrors[uuid]?.let { throw it }
            deleted += "$uid:$uuid"
        }
    }
}
