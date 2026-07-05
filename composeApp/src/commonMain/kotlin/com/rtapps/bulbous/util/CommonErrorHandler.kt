package com.rtapps.bulbous.util

import com.rtapps.bulbous.model.WizError

/**
 * Common error handling utilities.
 *
 * All typed-error helpers ([handleNetworkError], [handleProtocolError], [handleBulbError],
 * [handleDiscoveryError], [handleStorageError], [handleUnknownError]) are thin aliases over the
 * single generic [handleError] — they used to be 6 near-identical copies (same message
 * formatting, same logging call, differing only in the [WizError] subtype constructed).
 */
object CommonErrorHandler {
    private val logger = AppLogger("CommonErrorHandler")

    /**
     * Builds a [WizError] via [factory], logs it, and returns it. Every specific `handleXError`
     * below is this function with a fixed [factory] and log label.
     */
    fun <E : WizError> handleError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null,
        label: String = "Error",
        factory: (String, Throwable) -> E
    ): E {
        val error = factory("$context.$operation failed: ${e.message}", e)

        logger.e(
            context,
            "$label in $operation",
            context = additionalInfo ?: mapOf("error" to (e.message ?: "Unknown")),
            throwable = e
        )

        return error
    }

    fun handleNetworkError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.NetworkError = handleError(context, operation, e, additionalInfo, "Network error") { msg, cause -> WizError.NetworkError(msg, cause) }

    fun handleProtocolError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.ProtocolError = handleError(context, operation, e, additionalInfo, "Protocol error") { msg, cause -> WizError.ProtocolError(msg, cause) }

    fun handleBulbError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.BulbError = handleError(context, operation, e, additionalInfo, "Bulb error") { msg, cause -> WizError.BulbError(msg, cause) }

    fun handleDiscoveryError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.DiscoveryError = handleError(context, operation, e, additionalInfo, "Discovery error") { msg, cause -> WizError.DiscoveryError(msg, cause) }

    fun handleStorageError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.StorageError = handleError(context, operation, e, additionalInfo, "Storage error") { msg, cause -> WizError.StorageError(msg, cause) }

    fun handleUnknownError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.UnknownError = handleError(context, operation, e, additionalInfo, "Unknown error") { msg, cause -> WizError.UnknownError(msg, cause) }

    fun createError(
        context: String,
        operation: String,
        message: String,
        additionalInfo: Map<String, Any>? = null
    ): WizError {
        val error = WizError.UnknownError("$context.$operation failed: $message")

        logger.e(
            context,
            "Custom error in $operation",
            context = additionalInfo ?: mapOf("message" to message)
        )

        return error
    }

    fun logError(
        context: String,
        operation: String,
        message: String,
        additionalInfo: Map<String, Any>? = null
    ) {
        logger.e(
            context,
            "Error in $operation",
            context = additionalInfo ?: mapOf("message" to message)
        )
    }

    fun <T> checkResult(
        context: String,
        operation: String,
        result: Result<T>,
        additionalInfo: Map<String, Any>? = null
    ): WizError? {
        if (result.isFailure) {
            val e = result.exceptionOrNull() ?: return createError(
                context,
                operation,
                "Unknown error",
                additionalInfo
            )

            return handleUnknownError(
                context,
                operation,
                e,
                additionalInfo
            )
        }
        return null
    }
}
