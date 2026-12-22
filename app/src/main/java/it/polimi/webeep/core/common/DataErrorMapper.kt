package it.polimi.webeep.core.common

import java.io.IOException
import kotlin.io.FileSystemException

private const val INVALID_TOKEN_CODE = "invalidtoken"

// accessexception does not mean the session is over: TokenInterceptor confirms it and lets invalidtoken through when it is.
private val FORBIDDEN_MOODLE_CODES = setOf("accessexception", "nopermissions")

/** Classifies a failure into a [DataError]; the order of the branches matters because [MoodleException] is an `IOException`. */
fun Throwable.toDataError(): DataError = when (this) {
    // MoodleException is an IOException: it must be matched first.
    is MoodleException -> moodleDataError(errorCode)
    is FileSystemException -> DataError.Storage
    is IOException -> if (isOutOfSpace()) DataError.Storage else DataError.Network
    is MissingTokenException -> DataError.Unauthorized
    else -> DataError.Unknown
}

private fun moodleDataError(errorCode: String): DataError = when (errorCode) {
    INVALID_TOKEN_CODE -> DataError.Unauthorized
    in FORBIDDEN_MOODLE_CODES -> DataError.Forbidden
    else -> DataError.Server(errorCode)
}

// Android surfaces a full disk as a plain IOException (ENOSPC), with no dedicated subclass.
private fun IOException.isOutOfSpace() = message?.contains("ENOSPC") == true || message?.contains("No space left") == true
