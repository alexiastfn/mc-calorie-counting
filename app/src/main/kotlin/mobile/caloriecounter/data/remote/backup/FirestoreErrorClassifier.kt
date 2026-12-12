package mobile.caloriecounter.data.remote.backup

enum class FirestoreErrorCode {
    PERMISSION_DENIED,
    INVALID_ARGUMENT,
    OUT_OF_RANGE,
    DATA_LOSS,
    NOT_FOUND,
    UNAVAILABLE,
    DEADLINE_EXCEEDED,
    OTHER,
}

class FirestoreOperationException(
    val code: FirestoreErrorCode,
    cause: Throwable? = null,
) : RuntimeException(code.name, cause)

enum class ErrorDisposition {
    REJECT,
    RETRY,
}

object FirestoreErrorClassifier {

    fun classify(code: FirestoreErrorCode): ErrorDisposition = when (code) {
        FirestoreErrorCode.PERMISSION_DENIED,
        FirestoreErrorCode.INVALID_ARGUMENT,
        FirestoreErrorCode.OUT_OF_RANGE,
        FirestoreErrorCode.DATA_LOSS,
        -> ErrorDisposition.REJECT
        else -> ErrorDisposition.RETRY
    }

    fun classify(error: Throwable): ErrorDisposition = when (error) {
        is FirestoreOperationException -> classify(error.code)
        is IllegalArgumentException -> ErrorDisposition.REJECT
        else -> ErrorDisposition.RETRY
    }

    fun isNotFound(error: Throwable): Boolean =
        error is FirestoreOperationException && error.code == FirestoreErrorCode.NOT_FOUND
}
