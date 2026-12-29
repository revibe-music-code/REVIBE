/*
 * Copyright (C) 2026 REVIBE
 *
 * SPDX-License-Identifier: GPL-3.0
 */

package com.dd3boh.outertune.control

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.content.FileProvider
import com.dd3boh.outertune.BuildConfig
import com.dd3boh.outertune.control.ControlModels.Release
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads a ReVibe Control release and checks it before Android is ever asked to install it.
 *
 * Nothing here installs silently: [install] only opens Android's own confirmation screen. The APK
 * must match the published SHA-256, the installed package name and the installed signing
 * certificate, and must not be older than the running build.
 */
@Singleton
class ControlUpdateInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    sealed interface Failure {
        data object NoDigest : Failure
        data object DigestMismatch : Failure
        data object PackageMismatch : Failure
        data object SignatureMismatch : Failure
        data object Downgrade : Failure
        data object Unreadable : Failure
        data object Download : Failure
    }

    sealed interface State {
        data object Idle : State
        data class Downloading(val bytes: Long, val total: Long?) : State
        data object Verifying : State
        data object Verified : State
        data class Failed(val why: Failure) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state.asStateFlow()

    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    @Volatile
    private var busy = false
    private var verifiedApk: File? = null

    val apk: File get() = File(context.cacheDir, APK_NAME)

    suspend fun download(release: Release) = withContext(Dispatchers.IO) {
        if (busy) return@withContext
        val url = release.downloadUrl
        if (url.isNullOrBlank()) {
            _state.value = State.Failed(Failure.Download)
            return@withContext
        }
        clear()
        busy = true
        try {
            _state.value = State.Downloading(0, null)
            val request = Request.Builder().url(url).get().build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    _state.value = State.Failed(Failure.Download)
                    return@withContext
                }
                val total = response.body?.contentLength()?.takeIf { it > 0 }
                val source = response.body?.byteStream() ?: run {
                    _state.value = State.Failed(Failure.Download)
                    return@withContext
                }
                source.use { input ->
                    apk.outputStream().use { out ->
                        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                        var bytes = 0L
                        while (true) {
                            if (!currentCoroutineContext().isActive) return@withContext
                            val read = input.read(buffer)
                            if (read < 0) break
                            out.write(buffer, 0, read)
                            bytes += read
                            _state.value = State.Downloading(bytes, total)
                        }
                        out.flush()
                    }
                }
            }
            _state.value = State.Verifying
            val failure = verify(release, apk)
            if (failure == null) {
                verifiedApk = apk
                _state.value = State.Verified
            } else {
                clear()
                _state.value = State.Failed(failure)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not download the release", e)
            clear()
            _state.value = State.Failed(Failure.Download)
        } finally {
            busy = false
        }
    }

    @Suppress("DEPRECATION")
    internal fun verify(release: Release, file: File): Failure? {
        val expected = release.normalizedDigest ?: return Failure.NoDigest
        if (!file.exists()) return Failure.Download
        if (sha256File(file) != expected) return Failure.DigestMismatch

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val archive = context.packageManager.getPackageArchiveInfo(file.absolutePath, flags)
            ?: return Failure.Unreadable
        if (archive.packageName != BuildConfig.APPLICATION_ID) return Failure.PackageMismatch
        val own = context.packageManager.getPackageInfo(context.packageName, flags)

        val archiveCerts = signingCertificates(archive.signingInfo?.apkContentsSigners, archive.signatures)
        val ownCerts = signingCertificates(own.signingInfo?.apkContentsSigners, own.signatures)
        if (archiveCerts.isEmpty() || archiveCerts != ownCerts) return Failure.SignatureMismatch

        val archiveCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archive.longVersionCode
        } else {
            archive.versionCode.toLong()
        }
        val ownCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            own.longVersionCode
        } else {
            own.versionCode.toLong()
        }
        if (archiveCode < ownCode) return Failure.Downgrade
        return null
    }

    private fun signingCertificates(signing: Array<Signature>?, legacy: Array<Signature>?): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            signing ?: emptyArray()
        } else {
            legacy ?: emptyArray()
        }
        return signatures.map(::certificateDigest).toSet()
    }

    private fun certificateDigest(signature: Signature): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            sha256(signature.toByteArray())
        } else {
            @Suppress("DEPRECATION")
            signature.toCharsString().lowercase()
        }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().hex()
    }

    /** Android shows its own install confirmation. No silent install, no permission escalation. */
    fun install() {
        val file = verifiedApk?.takeIf { _state.value == State.Verified } ?: return
        val uri: Uri = FileProvider.getUriForFile(context, "${BuildConfig.APPLICATION_ID}.FileProvider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun clear() {
        busy = false
        verifiedApk = null
        apk.delete()
        _state.value = State.Idle
    }

    private companion object {
        const val TAG = "ControlUpdateInstaller"
        const val APK_NAME = "revibe-control-update.apk"

        fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

        fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).hex()
    }
}
