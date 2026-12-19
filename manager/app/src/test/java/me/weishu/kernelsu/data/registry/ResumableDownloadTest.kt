package me.weishu.kernelsu.data.registry

import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.CancellationException

class ResumableDownloadTest {
    @get:Rule val temp = TemporaryFolder()

    private val bytes = "abcdef"
    private val expected = ExpectedFile(
        bytes.length.toLong(),
        MessageDigest.getInstance("SHA-256").digest(bytes.toByteArray()).joinToString("") { "%02x".format(it) },
    )

    private fun response(
        code: Int, payload: String, range: String? = null, encoding: String? = null,
        etag: String? = null, url: String = "https://example.test/app.apk",
    ): Response =
        Response.Builder()
            .request(Request.Builder().url(url).build())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("Test response")
            .body(payload.toByteArray().toResponseBody())
            .apply {
                range?.let { header("Content-Range", it) }
                encoding?.let { header("Content-Encoding", it) }
                etag?.let { header("ETag", it) }
            }
            .build()

    @Test fun interruptedDownloadResumesFromSavedOffset() {
        val target = temp.root.resolve("update.apk")
        val part = resumableDownloadPart(target)
        assertThrows(IOException::class.java) {
            downloadResumable(target, expected, open = {
                assertEquals(0L, it)
                response(200, "abc")
            })
        }
        assertFalse(target.exists())
        assertEquals("abc", part.readText())

        val progress = mutableListOf<Long>()
        val result = downloadResumable(target, expected, open = {
            assertEquals(3L, it)
            response(206, "def", "bytes 3-5/6")
        }, onProgress = { progress.add(it) })

        assertEquals(bytes, result.readText())
        assertEquals(listOf(3L, 6L), progress)
        assertFalse(part.exists())
    }

    @Test fun serverIgnoringRangeReplacesPartialInsteadOfAppending() {
        val target = temp.root.resolve("update.apk")
        resumableDownloadPart(target).writeText("old")
        val result = downloadResumable(target, expected, open = {
            assertEquals(3L, it)
            response(200, bytes)
        })
        assertEquals(bytes, result.readText())
    }

    @Test fun invalidRangeResponsesRetryFromZero() {
        val target = temp.root.resolve("update.apk")
        val part = resumableDownloadPart(target)
        val invalidResponses = listOf(
            { response(416, "", "bytes */6") },
            { response(206, "def", "bytes 2-4/6") },
            { response(206, "def", "bytes 3-5/7") },
            { response(206, "de", "bytes 3-4/6") },
            { response(206, "de", "bytes 3-5/6") },
            { response(206, "def", "bytes 3-5/6", encoding = "gzip") },
        )
        for (invalid in invalidResponses) {
            part.writeText("abc")
            val offsets = mutableListOf<Long>()
            val result = downloadResumable(target, expected, open = { offset ->
                offsets.add(offset)
                if (offset == 0L) response(200, bytes) else invalid()
            })
            assertEquals(listOf(3L, 0L), offsets)
            assertEquals(bytes, result.readText())
        }
    }

    @Test fun failedHttpRequestPreservesSavedBytes() {
        val target = temp.root.resolve("update.apk")
        val part = resumableDownloadPart(target).apply { writeText("abc") }
        assertThrows(IOException::class.java) {
            downloadResumable(target, expected, open = { response(503, "") })
        }
        assertEquals("abc", part.readText())
        assertFalse(target.exists())
    }

    @Test fun pausingKeepsTheBytesAlreadyWritten() {
        val target = temp.root.resolve("update.apk")
        val part = resumableDownloadPart(target)
        var paused = false
        assertThrows(CancellationException::class.java) {
            downloadResumable(
                target, expected,
                open = { response(200, "abc") },
                onProgress = { if (it == 3L) paused = true },
                checkActive = { if (paused) throw CancellationException() },
            )
        }
        assertEquals("abc", part.readText())
        assertFalse(target.exists())
    }

    @Test fun digestMismatchDiscardsPartialAndNeverPublishes() {
        val target = temp.root.resolve("update.apk")
        val part = resumableDownloadPart(target).apply { writeText("abc") }
        val failure = assertThrows(DownloadVerificationException::class.java) {
            downloadResumable(target, expected, open = { response(206, "xyz", "bytes 3-5/6") })
        }
        assertEquals(DownloadVerificationException.Reason.SHA256_MISMATCH, failure.reason)
        assertFalse(part.exists())
        assertFalse(target.exists())
    }

    @Test fun oversizedResponseIsRejected() {
        val target = temp.root.resolve("update.apk")
        val failure = assertThrows(DownloadVerificationException::class.java) {
            downloadResumable(target, expected, open = { response(200, "abcdefg") })
        }
        assertEquals(DownloadVerificationException.Reason.SIZE_MISMATCH, failure.reason)
        assertFalse(resumableDownloadPart(target).exists())
        assertFalse(target.exists())
    }

    @Test fun completePartialIsVerifiedBeforePublishWithoutNetworking() {
        val target = temp.root.resolve("update.apk")
        val part = resumableDownloadPart(target).apply { writeText(bytes) }
        assertEquals(bytes, downloadResumable(target, expected, open = { error("Unexpected HTTP call") }).readText())
        assertFalse(part.exists())
    }

    private fun saveUnverifiedPartial(etag: String?) = temp.root.resolve("module.zip").also { target ->
        var paused = false
        assertThrows(CancellationException::class.java) {
            downloadWithValidator(target, open = { _, _ -> response(200, bytes, etag = etag) },
                onProgress = { offset, _ -> if (offset == 0L) paused = true },
                checkActive = { if (paused) throw CancellationException() })
        }
        // Leave a partially written body as if an interruption occurred after the first chunk.
        resumableDownloadPart(target).writeText("abc")
        assertFalse(target.exists())
    }

    @Test fun thirdPartyResumeRequiresSameStrongEtagAndExactRange() {
        val etag = "\"revision-1\""
        val target = saveUnverifiedPartial(etag)
        val result = downloadWithValidator(target, open = { offset, validator ->
            assertEquals(3L, offset)
            assertEquals(etag, validator)
            response(206, "def", "bytes 3-5/6", etag = etag)
        })
        assertEquals(bytes, result.readText())
        assertFalse(resumableDownloadPart(target).exists())
    }

    @Test fun thirdPartyChangedEntityOrRedirectNeverAppends() {
        val etag = "\"revision-1\""
        val invalid = listOf(
            response(206, "def", "bytes 3-5/6", etag = "\"revision-2\""),
            response(206, "def", "bytes 3-5/6", etag = etag, url = "https://example.test/other.zip"),
            response(206, "def", "bytes 2-4/6", etag = etag),
            response(416, "", "bytes */3", etag = etag),
        )
        invalid.forEach { bad ->
            val target = saveUnverifiedPartial(etag)
            val offsets = mutableListOf<Long>()
            val result = downloadWithValidator(target, open = { offset, _ ->
                offsets.add(offset)
                if (offset == 0L) response(200, "uvwxyz") else bad
            })
            assertEquals(listOf(3L, 0L), offsets)
            assertEquals("uvwxyz", result.readText())
            result.delete()
        }
    }

    @Test fun thirdPartyWeakOrMissingEtagStartsOver() {
        for (etag in listOf(null, "W/\"revision-1\"")) {
            val target = saveUnverifiedPartial(etag)
            val result = downloadWithValidator(target, open = { offset, validator ->
                assertEquals(0L, offset)
                assertNull(validator)
                response(200, bytes)
            })
            assertEquals(bytes, result.readText())
            result.delete()
        }
    }

    @Test fun thirdPartyIfRangeFullBodyReplacesPartial() {
        val target = saveUnverifiedPartial("\"revision-1\"")
        val result = downloadWithValidator(target, open = { offset, _ ->
            assertEquals(3L, offset)
            response(200, "uvwxyz", etag = "\"revision-2\"")
        })
        assertEquals("uvwxyz", result.readText())
    }
}
