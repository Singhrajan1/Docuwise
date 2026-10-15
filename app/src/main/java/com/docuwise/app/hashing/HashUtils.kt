package com.docuwise.app.hashing

import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

object HashUtils {

    private const val SPARSE_CHUNK_SIZE = 8192 // 8 KB

    /**
     * Computes sparse hash: first 8KB + last 8KB of the file.
     * Extremely fast, avoiding reading 95%+ of the file content.
     */
    fun computeSparseHash(file: File): String {
        val length = file.length()
        val digest = MessageDigest.getInstance("SHA-256")

        if (length <= SPARSE_CHUNK_SIZE * 2) {
            return computeFullSha256(file)
        }

        RandomAccessFile(file, "r").use { raf ->
            val buffer = ByteArray(SPARSE_CHUNK_SIZE)

            // Read header
            raf.seek(0)
            val headerRead = raf.read(buffer, 0, SPARSE_CHUNK_SIZE)
            if (headerRead > 0) {
                digest.update(buffer, 0, headerRead)
            }

            // Read footer
            raf.seek(length - SPARSE_CHUNK_SIZE)
            val footerRead = raf.read(buffer, 0, SPARSE_CHUNK_SIZE)
            if (footerRead > 0) {
                digest.update(buffer, 0, footerRead)
            }
        }

        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /**
     * Computes full cryptographic SHA-256 hash.
     * Streaming with 32KB buffer to minimize memory footprint.
     */
    fun computeFullSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32768)

        FileInputStream(file).use { fis ->
            var bytesRead: Int
            while (fis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }

        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
