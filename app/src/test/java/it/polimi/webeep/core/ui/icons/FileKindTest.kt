package it.polimi.webeep.core.ui.icons

import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindTest {

    @Test
    fun `every kind is recognised from an extension`() {
        val expected = mapOf(
            "dispensa.pdf" to FileKind.Pdf,
            "relazione.docx" to FileKind.Document,
            "voti.csv" to FileKind.Sheet,
            "lezione.pptx" to FileKind.Slides,
            "progetto.tgz" to FileKind.Archive,
            "schema.svg" to FileKind.Image,
            "lezione.mkv" to FileKind.Video,
            "registrazione.m4a" to FileKind.Audio,
            "Main.java" to FileKind.Code,
            "leggimi.md" to FileKind.Text,
            "firmware.bin" to FileKind.Generic
        )

        expected.forEach { (name, kind) -> assertEquals(name, kind, fileKindOf(name)) }
    }

    @Test
    fun `the case of the extension does not matter`() {
        assertEquals(FileKind.Pdf, fileKindOf("ESAME.PDF"))
        assertEquals(FileKind.Sheet, fileKindOf("Dati.XlSx"))
    }

    @Test
    fun `a name without extension is generic`() {
        assertEquals(FileKind.Generic, fileKindOf("Makefile"))
        assertEquals(FileKind.Generic, fileKindOf("pdf"))
        assertEquals(FileKind.Generic, fileKindOf(""))
    }

    @Test
    fun `a hidden file is judged by what follows its dot`() {
        assertEquals(FileKind.Generic, fileKindOf(".gitignore"))
        assertEquals(FileKind.Text, fileKindOf(".log"))
    }

    @Test
    fun `only the last extension counts`() {
        assertEquals(FileKind.Archive, fileKindOf("esercizi.v2.pdf.zip"))
        assertEquals(FileKind.Pdf, fileKindOf("capitolo.1.3.pdf"))
    }
}
