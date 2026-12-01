package com.gt15.ondevice_kit

/**
 * Thrown when an on-device AI operation fails. [cause] holds the platform error.
 *
 * [isRetryable] is true for transient failures (e.g. a model download interrupted by the network):
 * the same call is likely to succeed later.
 */
public class OndeviceKitException(
    message: String?,
    cause: Throwable? = null,
    public val isRetryable: Boolean = false,
) : Exception(message, cause)
