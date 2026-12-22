package it.polimi.webeep.feature.course.presentation

import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import org.junit.Assert.assertEquals
import org.junit.Test

class BulkActionTest {

    private fun file(name: String, size: Long? = 10L) =
        DownloadableFile.of("https://webeep.polimi.it/webservice/pluginfile.php/1/$name", name, sizeBytes = size)

    private val a = file("a")
    private val b = file("b")
    private val c = file("c")

    private fun copy(file: DownloadableFile, localName: String = file.localName) =
        file.key to DownloadedCopy(file.key, localName, 10L, null)

    private fun active(vararg states: Pair<DownloadableFile, DownloadState>) = DownloadSnapshot(
        active = states.associate {
            it.first.key to it.second
        }
    )

    @Test
    fun `several files not downloaded can be downloaded together`() {
        assertEquals(BulkAction.Download(listOf(a, b), 20L, false), bulkActionFor(listOf(a, b), DownloadSnapshot()))
    }

    @Test
    fun `one file has no action for all`() {
        assertEquals(BulkAction.None, bulkActionFor(listOf(a), DownloadSnapshot()))
        assertEquals(BulkAction.None, bulkActionFor(emptyList(), DownloadSnapshot()))
    }

    @Test
    fun `nothing to offer when all but one are on the device`() {
        val snapshot = DownloadSnapshot(copies = mapOf(copy(a), copy(b)))

        assertEquals(BulkAction.None, bulkActionFor(listOf(a, b), snapshot))
        assertEquals(BulkAction.None, bulkActionFor(listOf(a, b, c), snapshot))
    }

    @Test
    fun `outdated and failed files count as pending`() {
        val snapshot = DownloadSnapshot(
            active = mapOf(b.key to DownloadState.Failed(outOfSpace = true)),
            copies = mapOf(copy(a, "older"), copy(c))
        )

        assertEquals(BulkAction.Download(listOf(a, b), 20L, false), bulkActionFor(listOf(a, b, c), snapshot))
    }

    @Test
    fun `several running downloads can be stopped together`() {
        val snapshot = active(a to DownloadState.Queued, b to DownloadState.Downloading(5))

        assertEquals(BulkAction.Cancel(listOf(a, b)), bulkActionFor(listOf(a, b), snapshot))
    }

    @Test
    fun `stopping covers the files not queued yet, but not the finished ones`() {
        val snapshot = active(a to DownloadState.Queued, b to DownloadState.Queued).copy(copies = mapOf(copy(c)))
        val waiting = file("d")

        assertEquals(BulkAction.Cancel(listOf(a, b, waiting)), bulkActionFor(listOf(a, b, c, waiting), snapshot))
    }

    @Test
    fun `with a single running download the others can still be started`() {
        val snapshot = active(a to DownloadState.Downloading(null))

        assertEquals(BulkAction.Download(listOf(b, c), 20L, false), bulkActionFor(listOf(a, b, c), snapshot))
        assertEquals(BulkAction.None, bulkActionFor(listOf(a, b), snapshot))
    }

    @Test
    fun `unknown sizes are left out of the total and reported`() {
        val unknown = file("u", size = null)

        assertEquals(BulkAction.Download(listOf(a, unknown), 10L, true), bulkActionFor(listOf(a, unknown), DownloadSnapshot()))
    }
}
