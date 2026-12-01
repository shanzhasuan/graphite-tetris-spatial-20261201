package com.example.graphitetetris.p12d60101

import com.example.graphitetetris.p12d60101.content.ScoreFile
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ScoreFileTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test fun savesOnlyHigherScoresAndNextInstanceReadsThem() {
        val path = File(tmp.root, "record")
        val store = ScoreFile(path) { 420L }
        assertEquals(420L, store.read())
        assertFalse(store.save(100))
        assertFalse(path.exists())
        assertTrue(store.save(500))
        assertEquals(500L, ScoreFile(path).read())
        assertTrue(ScoreFile(path).save(900))
        assertEquals(900L, store.read())
    }

    @Test fun invalidSavedRecordIsNotClobbered() {
        val path = tmp.newFile().apply { writeText("incomplete") }
        val store = ScoreFile(path)
        assertNull(store.read())
        assertFalse(store.save(500))
        assertEquals("incomplete", path.readText())
    }

    @Test fun writeToMissingDirectoryDoesNotProduceARecord() {
        val path = File(tmp.root, "missing/record")
        val store = ScoreFile(path)
        assertFalse(store.save(500))
        assertFalse(path.exists())
    }
}
