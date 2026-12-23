package it.polimi.webeep.feature.fileviewer.domain

import java.io.File

/** Where audio or video is played from. */
sealed interface MediaSource {
    /** A copy already on the device. */
    data class Local(val file: File) : MediaSource

    /** Streamed from [url], which carries no token. */
    data class Remote(val url: String) : MediaSource
}
