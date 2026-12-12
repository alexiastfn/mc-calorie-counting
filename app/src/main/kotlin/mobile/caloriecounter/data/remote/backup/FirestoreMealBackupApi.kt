package mobile.caloriecounter.data.remote.backup

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import mobile.caloriecounter.domain.BackupEntry
import mobile.caloriecounter.domain.BackupResult
import mobile.caloriecounter.domain.BackupUnavailableException
import mobile.caloriecounter.domain.MealBackupApi

interface FirestoreBackupGateway {
    suspend fun ensureSignedInUid(): String

    suspend fun upsertEntry(uid: String, entry: BackupEntry)

    suspend fun deleteEntry(uid: String, uuid: String)
}

class FirebaseFirestoreBackupGateway(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
) : FirestoreBackupGateway {

    override suspend fun ensureSignedInUid(): String {
        auth.currentUser?.uid?.let { return it }
        val result = auth.signInAnonymously().await()
        return result.user?.uid ?: throw BackupUnavailableException("Anonymous sign-in returned no user")
    }

    override suspend fun upsertEntry(uid: String, entry: BackupEntry) {
        val docRef = entryRef(uid, entry.uuid)
        val incomingUpdatedAt = entry.updatedAt.toEpochMilli()
        val payload = FirestoreBackupMapper.toDocument(entry)
        try {
            firestore.runTransaction { tx ->
                val snapshot = tx.get(docRef)
                val remoteUpdatedAt = snapshot.getLong(FirestoreBackupMapper.FIELD_UPDATED_AT)
                if (FirestoreBackupMapper.shouldOverwrite(remoteUpdatedAt, incomingUpdatedAt)) {
                    tx.set(docRef, payload)
                }
            }.await()
        } catch (e: FirebaseFirestoreException) {
            throw FirestoreOperationException(mapCode(e.code), e)
        }
    }

    override suspend fun deleteEntry(uid: String, uuid: String) {
        try {
            entryRef(uid, uuid).delete().await()
        } catch (e: FirebaseFirestoreException) {
            throw FirestoreOperationException(mapCode(e.code), e)
        }
    }

    private fun entryRef(uid: String, uuid: String): DocumentReference =
        firestore
            .collection(FirestoreBackupMapper.COLLECTION_USERS)
            .document(uid)
            .collection(FirestoreBackupMapper.COLLECTION_ENTRIES)
            .document(uuid)

    private fun mapCode(code: FirebaseFirestoreException.Code): FirestoreErrorCode = when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> FirestoreErrorCode.PERMISSION_DENIED
        FirebaseFirestoreException.Code.INVALID_ARGUMENT -> FirestoreErrorCode.INVALID_ARGUMENT
        FirebaseFirestoreException.Code.OUT_OF_RANGE -> FirestoreErrorCode.OUT_OF_RANGE
        FirebaseFirestoreException.Code.DATA_LOSS -> FirestoreErrorCode.DATA_LOSS
        FirebaseFirestoreException.Code.NOT_FOUND -> FirestoreErrorCode.NOT_FOUND
        FirebaseFirestoreException.Code.UNAVAILABLE -> FirestoreErrorCode.UNAVAILABLE
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> FirestoreErrorCode.DEADLINE_EXCEEDED
        else -> FirestoreErrorCode.OTHER
    }
}

class FirestoreMealBackupApi(
    private val gateway: FirestoreBackupGateway,
) : MealBackupApi {

    override suspend fun upsert(entries: List<BackupEntry>): BackupResult {
        if (entries.isEmpty()) return BackupResult(emptySet())
        val uid = requireUid()
        val accepted = mutableSetOf<String>()
        val rejected = mutableSetOf<String>()

        for (entry in entries) {
            try {
                gateway.upsertEntry(uid, entry)
                accepted += entry.uuid
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupUnavailableException) {
                throw e
            } catch (e: Throwable) {
                when (FirestoreErrorClassifier.classify(e)) {
                    ErrorDisposition.REJECT -> rejected += entry.uuid
                    ErrorDisposition.RETRY -> throw BackupUnavailableException(cause = e)
                }
            }
        }
        return BackupResult(accepted = accepted, rejected = rejected)
    }

    override suspend fun delete(uuids: List<String>): BackupResult {
        if (uuids.isEmpty()) return BackupResult(emptySet())
        val uid = requireUid()
        val accepted = mutableSetOf<String>()
        val rejected = mutableSetOf<String>()

        for (uuid in uuids) {
            try {
                gateway.deleteEntry(uid, uuid)
                accepted += uuid
            } catch (e: CancellationException) {
                throw e
            } catch (e: BackupUnavailableException) {
                throw e
            } catch (e: Throwable) {
                when {
                    FirestoreErrorClassifier.isNotFound(e) -> accepted += uuid
                    FirestoreErrorClassifier.classify(e) == ErrorDisposition.REJECT -> rejected += uuid
                    else -> throw BackupUnavailableException(cause = e)
                }
            }
        }
        return BackupResult(accepted = accepted, rejected = rejected)
    }

    private suspend fun requireUid(): String = try {
        gateway.ensureSignedInUid()
    } catch (e: CancellationException) {
        throw e
    } catch (e: BackupUnavailableException) {
        throw e
    } catch (e: Throwable) {
        throw BackupUnavailableException(cause = e)
    }

    companion object {
        fun create(): FirestoreMealBackupApi {
            val auth = FirebaseAuth.getInstance()
            val firestore = FirebaseFirestore.getInstance()
            firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
                .build()
            return FirestoreMealBackupApi(FirebaseFirestoreBackupGateway(auth, firestore))
        }
    }
}
