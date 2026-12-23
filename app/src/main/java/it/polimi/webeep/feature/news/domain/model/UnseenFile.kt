package it.polimi.webeep.feature.news.domain.model

import it.polimi.webeep.feature.sync.domain.model.FileChange

/** A [change] to a file of a course that the user has not seen yet; [id] is the one to mark it as seen with. */
data class UnseenFile(val id: Long, val change: FileChange)
