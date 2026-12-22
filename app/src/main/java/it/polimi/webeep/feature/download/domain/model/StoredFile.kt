package it.polimi.webeep.feature.download.domain.model

/**
 * A finished download as it takes up space on the device.
 *
 * @property courseName null when the course is not known, or the user is no longer enrolled in it.
 */
data class StoredFile(val localName: String, val sizeBytes: Long, val courseId: Int?, val courseName: String?)
