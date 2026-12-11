package com.dayflow.app.platform.update

import android.content.Context
import android.os.SystemClock
import com.dayflow.app.domain.update.ReleaseInfo
import com.dayflow.app.domain.update.UpdateConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads the release APK into the app's private cache (no storage permission, no FileProvider).
 * Resumable: an interrupted download keeps its ".part" file and continues with an HTTP Range request.
 * Every hop of GitHub's redirect chain must be https and on the allow-list in [UpdateConfig].
 */
@Singleton
class ApkDownloader @Inject constructor(@ApplicationContext private val ctx: Context) {
    sealed interface Progress {
        data class Downloading(val read: Long, val total: Long) : Progress
        data class Done(val file: File) : Progress
        data class Failed(val reason: String) : Progress
    }

    private val dir: File get() = File(ctx.cacheDir, "updates").apply { mkdirs() }

    /** Removes downloaded updates, except the file named [keepName] (and its .part). */
    fun cleanup(keepName: String? = null) {
        dir.listFiles()?.forEach { f ->
            if (keepName == null || (f.name != keepName && f.name != "$keepName.part")) f.delete()
        }
    }

    fun download(release: ReleaseInfo): Flow<Progress> = flow {
        val safe = release.tag.filter { it.isLetterOrDigit() || it == '.' || it == '-' }.ifEmpty { "update" }
        val target = File(dir, "dayflow-$safe.apk")
        val part = File(dir, "dayflow-$safe.apk.part")
        cleanup(keepName = target.name)

        if (target.isFile && target.length() == release.apkSize) {
            emit(Progress.Done(target))
            return@flow
        }
        val error = try {
            fetch(release, part) { read, total -> emit(Progress.Downloading(read, total)) }
        } catch (e: UnknownHostException) {
            "No internet connection. Tap Update to resume."
        } catch (e: SocketTimeoutException) {
            "The connection timed out. Tap Update to resume."
        } catch (e: IOException) {
            "The download was interrupted. Tap Update to resume."
        }
        if (error != null) {
            emit(Progress.Failed(error))
            return@flow
        }
        val size = part.length()
        if (size != release.apkSize) {
            if (size > release.apkSize) part.delete()
            emit(Progress.Failed("The download was incomplete. Tap Update to try again."))
            return@flow
        }
        val expected = release.sha256
        if (expected != null && !sha256(part).equals(expected, ignoreCase = true)) {
            part.delete()
            emit(Progress.Failed("The downloaded file failed its integrity check. Tap Update to download it again."))
            return@flow
        }
        target.delete()
        if (!part.renameTo(target)) {
            emit(Progress.Failed("Could not save the downloaded file."))
            return@flow
        }
        emit(Progress.Done(target))
    }.flowOn(Dispatchers.IO)

    /** Returns null on success, otherwise a user-readable reason. Throws IOException on network trouble. */
    private suspend fun fetch(release: ReleaseInfo, part: File, onProgress: suspend (Long, Long) -> Unit): String? {
        var url = release.apkUrl
        var resumeFrom = if (part.isFile) part.length() else 0L
        if (resumeFrom > release.apkSize) { part.delete(); resumeFrom = 0L }
        if (resumeFrom == release.apkSize) return null   // already complete; verified by the caller
        var hops = 0
        var restarted = false
        while (true) {
            if (!UpdateConfig.isAllowedUrl(url)) return "The download address is not trusted."
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 15_000
                conn.readTimeout = 20_000
                conn.setRequestProperty("User-Agent", "DAYFLOW-Android-Updater")
                conn.setRequestProperty("Accept", "application/octet-stream")
                conn.setRequestProperty("Accept-Encoding", "identity")
                if (resumeFrom > 0) conn.setRequestProperty("Range", "bytes=$resumeFrom-")
                when (val code = conn.responseCode) {
                    301, 302, 303, 307, 308 -> {
                        val location = conn.getHeaderField("Location") ?: return "GitHub sent an invalid redirect."
                        hops++
                        if (hops > 5) return "Too many redirects while downloading."
                        url = URL(URL(url), location).toString()
                    }
                    200, 206 -> {
                        val append = code == 206 && resumeFrom > 0
                        if (!append && resumeFrom > 0) { part.delete(); resumeFrom = 0L }   // server ignored Range: start over
                        return stream(conn, part, append, resumeFrom, release.apkSize, onProgress)
                    }
                    416 -> {
                        if (restarted) return "The download could not be resumed."
                        restarted = true
                        part.delete()
                        resumeFrom = 0L
                    }
                    else -> return "GitHub answered with error $code while downloading."
                }
            } finally {
                conn.disconnect()
            }
        }
    }

    private suspend fun stream(
        conn: HttpURLConnection, part: File, append: Boolean, startAt: Long, total: Long,
        onProgress: suspend (Long, Long) -> Unit,
    ): String? {
        var done = startAt
        var lastEmit = 0L
        conn.inputStream.use { input ->
            FileOutputStream(part, append).use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    done += n
                    if (done > UpdateConfig.MAX_APK_BYTES) return "The file is larger than expected."
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastEmit >= 150) { lastEmit = now; onProgress(done, total) }
                }
                out.fd.sync()
            }
        }
        onProgress(done, total)
        return null
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
