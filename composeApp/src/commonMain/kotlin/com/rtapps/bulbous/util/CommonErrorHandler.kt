package com.rtapps.bulbous.util

import com.rtapps.bulbous.model.WizError

/**
 * Common error handling utilities.
 */
object CommonErrorHandler {
    private val logger = AppLogger("CommonErrorHandler")
    
    fun handleNetworkError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.NetworkError {
        val error = WizError.NetworkError(
            "$context.$operation failed: ${e.message}",
            e
        )
        
        logger.e(
            context,
            "Network error in $operation",
            context = additionalInfo ?: mapOf("error" to (e.message ?: "Unknown")),
            throwable = e
        )
        
        return error
    }
    
    fun handleProtocolError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.ProtocolError {
        val error = WizError.ProtocolError(
            "$context.$operation failed: ${e.message}",
            e
        )
        
        logger.e(
            context,
            "Protocol error in $operation",
            context = additionalInfo ?: mapOf("error" to (e.message ?: "Unknown")),
            throwable = e
        )
        
        return error
    }
    
    fun handleBulbError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.BulbError {
        val error = WizError.BulbError(
            "$context.$operation failed: ${e.message}",
            e
        )
        
        logger.e(
            context,
            "Bulb error in $operation",
            context = additionalInfo ?: mapOf("error" to (e.message ?: "Unknown")),
            throwable = e
        )
        
        return error
    }
    
    fun handleDiscoveryError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.DiscoveryError {
        val error = WizError.DiscoveryError(
            "$context.$operation failed: ${e.message}",
            e
        )
        
        logger.e(
            context,
            "Discovery error in $operation",
            context = additionalInfo ?: mapOf("error" to (e.message ?: "Unknown")),
            throwable = e
        )
        
        return error
    }
    
    fun handleStorageError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.StorageError {
        val error = WizError.StorageError(
            "$context.$operation failed: ${e.message}",
            e
        )
        
        logger.e(
            context,
            "Storage error in $operation",
            context = additionalInfo ?: mapOf("error" to (e.message ?: "Unknown")),
            throwable = e
        )
        
        return error
    }
    
    fun handleUnknownError(
        context: String,
        operation: String,
        e: Throwable,
        additionalInfo: Map<String, Any>? = null
    ): WizError.UnknownError {
        val error = WizError.UnknownError(
            "$context.$operation failed: ${e.message}",
            e
        )
        
        logger.e(
            context,
            "Unknown error in $operation",
            context = additionalInfo ?: mapOf("error" to (e.message ?: "Unknown")),
            throwable = e
        )
        
        return error
    }
    
    fun createError(
        context: String,
        operation: String,
        message: String,
        additionalInfo: Map<String, Any>? = null
    ): WizError {
        val error = WizError.UnknownError(
            "$context.$operation failed: $message"
        )
        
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



