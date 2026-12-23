package it.polimi.webeep.feature.download.domain

import it.polimi.webeep.core.common.FileUtils
import it.polimi.webeep.feature.download.domain.model.DownloadSnapshot
import it.polimi.webeep.feature.download.domain.model.DownloadState
import it.polimi.webeep.feature.download.domain.model.DownloadableFile
import it.polimi.webeep.feature.download.domain.model.DownloadedCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadSnapshotTest {

    private val url = "https://webeep.polimi.it/webservice/pluginfile.php/55/mod_resource/content/1/notes.pdf"
    private val newRevision = url.replace("content/1/", "content/2/")

    private fun file(url: String = this.url, name: String = "notes.pdf", time: Long? = 100L) =
        DownloadableFile.of(url, name, timeModified = time)

    private fun copyOf(file: DownloadableFile) = DownloadedCopy(file.key, file.localName, 10L, file.timeModified)

    private fun snapshot(active: DownloadState? = null, copy: DownloadedCopy? = null) = DownloadSnapshot(
        active = active?.let { mapOf(file().key to it) }.orEmpty(),
        copies = copy?.let { mapOf(it.key to it) }.orEmpty()
    )

    @Test
    fun `a file never asked for is not started`() {
        assertEquals(DownloadState.NotStarted, snapshot().stateOf(file()))
    }

    @Test
    fun `a running download wins over a current copy`() {
        val copy = copyOf(file())

        assertEquals(DownloadState.Queued, snapshot(DownloadState.Queued, copy).stateOf(file()))
        assertEquals(DownloadState.Downloading(4), snapshot(DownloadState.Downloading(4), copy).stateOf(file()))
    }

    @Test
    fun `a current copy wins over an earlier failure`() {
        assertEquals(DownloadState.Completed, snapshot(DownloadState.Failed(), copyOf(file())).stateOf(file()))
    }

    @Test
    fun `a failure wins over an outdated copy`() {
        val old = copyOf(file(time = 50L))

        assertEquals(DownloadState.Failed(), snapshot(DownloadState.Failed(), old).stateOf(file()))
        assertEquals(DownloadState.UpdateAvailable, snapshot(copy = old).stateOf(file()))
        assertEquals(DownloadState.Failed(), snapshot(DownloadState.Failed()).stateOf(file()))
    }

    @Test
    fun `the same content with a new revision is still current`() {
        assertEquals(DownloadState.Completed, snapshot(copy = copyOf(file())).stateOf(file(url = newRevision)))
    }

    @Test
    fun `a renamed file with the same time is still current`() {
        assertEquals(DownloadState.Completed, snapshot(copy = copyOf(file())).stateOf(file(name = "Lecture 1.pdf")))
    }

    @Test
    fun `without a time on either side the local name decides`() {
        val untimed = file(time = null)

        assertEquals(DownloadState.Completed, snapshot(copy = copyOf(untimed)).stateOf(file()))
        assertEquals(DownloadState.Completed, snapshot(copy = copyOf(file())).stateOf(untimed))
        assertEquals(DownloadState.UpdateAvailable, snapshot(copy = copyOf(untimed)).stateOf(file(url = newRevision)))
    }

    @Test
    fun `a file never holds a token and ignores unknown sizes and times`() {
        val file = DownloadableFile.of("$url?token=secret", "notes.pdf", sizeBytes = 0L, timeModified = 0L)

        assertFalse("secret" in file.url)
        assertNull(file.sizeBytes)
        assertNull(file.timeModified)
        assertEquals(FileUtils.buildLocalFileName("notes.pdf", url), file.localName)
    }

    @Test
    fun `a name that would look like a partial file is changed`() {
        assertFalse(DownloadableFile.of(url, "video.part").localName.endsWith(".part"))
    }
}
