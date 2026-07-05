package com.rtapps.bulbous.model

/**
 * Represents errors that can occur during WiZ bulb operations.
 */
sealed class WizError(message: String, cause: Throwable? = null) : Throwable(message, cause) {
    /**
     * Network-related errors (timeouts, connection issues, etc.)
     */
    class NetworkError(message: String, cause: Throwable? = null) : WizError(message, cause)
    
    /**
     * Protocol errors (invalid responses, parsing issues, etc.)
     */
    class ProtocolError(message: String, cause: Throwable? = null) : WizError(message, cause)
    
    /**
     * Bulb-specific errors (invalid state, unsupported features, etc.)
     */
    class BulbError(message: String, cause: Throwable? = null) : WizError(message, cause)
    
    /**
     * Discovery-related errors
     */
    class DiscoveryError(message: String, cause: Throwable? = null) : WizError(message, cause)
    
    /**
     * Storage-related errors
     */
    class StorageError(message: String, cause: Throwable? = null) : WizError(message, cause)
    
    /**
     * Generic error for unexpected issues
     */
    class UnknownError(message: String, cause: Throwable? = null) : WizError(message, cause)
}



