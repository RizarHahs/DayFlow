package com.dayflow.app.data.update

import com.dayflow.app.domain.update.UpdateConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One request: "what is the latest release?". GitHub's /releases/latest never returns drafts or pre-releases.
 * Sends the previous ETag so an unchanged answer is a 304, which does not count against GitHub's rate limit.
 * Sends nothing about the user or their data.
 */
@Singleton
class GitHubReleaseClient @Inject constructor() {
    sealed interface Result {
        data class Fresh(val json: String, val etag: String?) : Result
        data object NotModified : Result
        data class Failed(val reason: String) : Result
    }

    suspend fun latest(etag: String?): Result = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val c = URL(UpdateConfig.LATEST_API).openConnection() as HttpURLConnection
            conn = c
            c.connectTimeout = 10_000
            c.readTimeout = 15_000
            c.instanceFollowRedirects = false
            c.setRequestProperty("Accept", "application/vnd.github+json")
            c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            c.setRequestProperty("User-Agent", "DAYFLOW-Android-Updater")
            if (etag != null) c.setRequestProperty("If-None-Match", etag)
            when (val code = c.responseCode) {
                200 -> Result.Fresh(readCapped(c), c.getHeaderField("ETag"))
                304 -> Result.NotModified
                403, 429 ->
                    if (code == 429 || c.getHeaderField("X-RateLimit-Remaining") == "0") {
                        Result.Failed("GitHub is limiting requests right now. Try again later.")
                    } else {
                        Result.Failed("GitHub refused the request (error $code).")
                    }
                404 -> Result.Failed("No release has been published yet.")
                else -> Result.Failed("GitHub answered with error $code.")
            }
        } catch (e: UnknownHostException) {
            Result.Failed("No internet connection.")
        } catch (e: SocketTimeoutException) {
            Result.Failed("GitHub did not answer in time.")
        } catch (e: IOException) {
            Result.Failed("Could not reach GitHub.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun readCapped(c: HttpURLConnection): String {
        val out = ByteArrayOutputStream()
        c.inputStream.use { input ->
            val buf = ByteArray(8 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                if (out.size() > 1_000_000) throw IOException("Response too large")
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }
}
