package mobile.caloriecounter.data.remote.backup

import mobile.caloriecounter.domain.BackupEntry

object FirestoreBackupMapper {

    const val COLLECTION_USERS = "users"
    const val COLLECTION_ENTRIES = "entries"

    const val FIELD_UUID = "uuid"
    const val FIELD_FOOD_ID = "foodId"
    const val FIELD_GRAMS = "grams"
    const val FIELD_MEAL_TYPE = "mealType"
    const val FIELD_LOGGED_AT = "loggedAt"
    const val FIELD_UPDATED_AT = "updatedAtEpochMillis"

    fun toDocument(entry: BackupEntry): Map<String, Any> = mapOf(
        FIELD_UUID to entry.uuid,
        FIELD_FOOD_ID to entry.foodId,
        FIELD_GRAMS to entry.grams,
        FIELD_MEAL_TYPE to entry.mealType.name,
        FIELD_LOGGED_AT to entry.loggedAt.toString(),
        FIELD_UPDATED_AT to entry.updatedAt.toEpochMilli(),
    )

    fun shouldOverwrite(remoteUpdatedAtMillis: Long?, incomingUpdatedAtMillis: Long): Boolean =
        remoteUpdatedAtMillis == null || incomingUpdatedAtMillis >= remoteUpdatedAtMillis
}
