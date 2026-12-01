package com.example.graphitetetris.p12d60101.content

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** An unavailable or corrupt record is not an empty record and must not be overwritten. */
internal class ScoreFile(private val file: File, private val legacy: () -> Long = { 0L }) {
    fun read(): Long? = runCatching {
        val path = file.toPath()
        val value = if (Files.notExists(path)) legacy() else file.readText(Charsets.UTF_8).trim().toLong()
        require(value >= 0)
        value
    }.getOrNull()

    fun save(score: Long): Boolean {
        val previous = read() ?: return false
        if (score <= previous) return false
        return runCatching {
            val staged = Files.createTempFile(file.toPath().parent, ".tetris-record-", ".tmp")
            try {
                FileOutputStream(staged.toFile()).use {
                    it.write(score.toString().toByteArray(Charsets.UTF_8))
                    it.fd.sync()
                }
                Files.move(staged, file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                true
            } finally {
                // Cleanup must not turn a committed write into a false failure.
                runCatching { Files.deleteIfExists(staged) }
            }
        }.getOrDefault(false)
    }
}
