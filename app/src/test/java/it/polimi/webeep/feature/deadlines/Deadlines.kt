package it.polimi.webeep.feature.deadlines

import it.polimi.webeep.feature.deadlines.domain.model.Deadline
import java.util.concurrent.TimeUnit

internal val HOUR = TimeUnit.HOURS.toMillis(1)
internal val DAY = TimeUnit.DAYS.toMillis(1)

/** An assignment due at [dueAt]; its page is the one of its id. */
internal fun deadline(
    id: Long,
    dueAt: Long,
    name: String = "Homework $id",
    courseName: String = "051234 - Analisi (Rossi Mario) [2026-27]",
    url: String? = "https://webeep.polimi.it/mod/assign/view.php?id=$id"
) = Deadline(eventId = id, courseId = 1, courseName = courseName, name = name, modName = "assign", dueAt = dueAt, url = url)
