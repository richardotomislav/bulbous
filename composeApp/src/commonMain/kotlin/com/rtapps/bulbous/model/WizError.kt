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
     * Protocol errors (invalid responses, parsing issues, etc.). [code] carries the bulb's own
     * JSON-RPC error code when the failure came from an error response (see [WizErrorCode]).
     */
    class ProtocolError(message: String, cause: Throwable? = null, val code: WizErrorCode? = null) : WizError(message, cause)

    /**
     * The bulb answered `-32602 Invalid params` to a write the app had already validated locally.
     * On current firmware that is the WiZ app's local-communication scope being narrower than
     * "Allow all controls" (Settings, Security, Allow local), not a parameter bug — the write was
     * clamped into the bulb's own reported range before it was sent (docs/wiz-protocol.md).
     */
    class LocalControlRestrictedError(
        message: String = WizConstants.ERROR_ALLOW_ALL_CONTROLS,
        cause: Throwable? = null
    ) : WizError(message, cause)
    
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

/**
 * This failure as the permissions failure it really is, when the bulb refused a locally validated
 * write with `-32602` — the WiZ app's local-control scope, not the parameters. Null for every
 * other failure, so callers keep their own error.
 */
fun Throwable.asLocalControlRestrictionOrNull(): WizError.LocalControlRestrictedError? =
    (this as? WizError.ProtocolError)
        ?.takeIf { it.code == WizErrorCode.INVALID_PARAMS }
        ?.let { WizError.LocalControlRestrictedError(cause = it) }



