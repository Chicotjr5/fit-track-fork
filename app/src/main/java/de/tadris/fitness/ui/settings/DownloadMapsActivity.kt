/*
 * Copyright (c) 2026 Jannis Scheibe <jannis@tadris.de>
 *
 * This file is part of FitoTrack
 *
 * FitoTrack is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     FitoTrack is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package de.tadris.fitness.ui.settings

import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.documentfile.provider.DocumentFile
import de.tadris.fitness.Instance
import de.tadris.fitness.R
import de.tadris.fitness.ui.theme.FitoTrackTheme
import de.tadris.fitness.util.FitoTrackThemes
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL

/**
 * Parts of this file were taken from the OpenTracks OSMDashboard
 * -> https://github.com/OpenTracksApp/OSMDashboard/blob/34ba6b91d0aaffe0c12d4653fa38655d5f388227/src/main/java/de/storchp/opentracks/osmplugin/DownloadActivity.java
 *
 * it is licensed under the Apache License 2.0
 */
class DownloadMapsActivity : AppCompatActivity() {

    private lateinit var mapsUrl: String
    private var downloadTask: DownloadTask? = null

    private var isDownloading by mutableStateOf(false)
    private var progressPercent by mutableIntStateOf(0)
    private var statusMessage by mutableStateOf<String?>(null)

    private var pendingDownloadUri by mutableStateOf<Uri?>(null)
    private var pendingOverwriteUri by mutableStateOf<Uri?>(null)
    private var showCancelDialog by mutableStateOf(false)

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        FitoTrackThemes(this).updateDarkModeSetting()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        mapsUrl = getString(R.string.urlDownloadMaps)

        setContent {
            FitoTrackTheme {
                BackHandler(enabled = isDownloading) {
                    showCancelDialog = true
                }

                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = { Text(stringResource(R.string.downloadMapsTitle)) },
                            navigationIcon = {
                                IconButton(
                                    onClick = {
                                        if (isDownloading) {
                                            showCancelDialog = true
                                        } else {
                                            finish()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = null,
                                    )
                                }
                            },
                        )
                    }
                ) { padding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                    ) {
                        val currentStatus = statusMessage
                        if (isDownloading || currentStatus != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                if (currentStatus != null) {
                                    Text(
                                        text = currentStatus,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                if (isDownloading) {
                                    if (progressPercent <= 0) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    } else {
                                        LinearProgressIndicator(
                                            progress = { progressPercent / 100f },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }
                        }

                        AndroidView(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    webViewClient = object : WebViewClient() {
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: android.webkit.WebResourceRequest?,
                                        ): Boolean {
                                            val uri = request?.url ?: return true
                                            val baseUri = Uri.parse(mapsUrl)
                                            Log.d("DownloadMaps", "URL: $uri")
                                            if (uri.scheme != "https" ||
                                                uri.host != baseUri.host ||
                                                !(uri.path?.startsWith(baseUri.path.orEmpty()) ?: false)
                                            ) {
                                                return true // don't load URLs outside the base URL
                                            }
                                            val lastPathSegment = uri.lastPathSegment
                                            if (lastPathSegment != null && lastPathSegment.endsWith(".map")) {
                                                if (isDownloadInProgress()) {
                                                    Toast.makeText(
                                                        applicationContext,
                                                        R.string.alreadyDownloading,
                                                        Toast.LENGTH_LONG
                                                    ).show()
                                                    return true
                                                }
                                                pendingDownloadUri = uri
                                                return true
                                            }
                                            return false
                                        }
                                    }
                                    loadUrl(mapsUrl)
                                }
                            },
                            onRelease = { webView ->
                                webView.stopLoading()
                                webView.destroy()
                            },
                        )
                    }
                }

                pendingDownloadUri?.let { uri ->
                    val mapName = uri.lastPathSegment.orEmpty()
                    AlertDialog(
                        onDismissRequest = { pendingDownloadUri = null },
                        title = { Text(stringResource(R.string.actionDownloadMap)) },
                        text = { Text(stringResource(R.string.downloadMapConfirmation, mapName)) },
                        confirmButton = {
                            TextButton(onClick = {
                                pendingDownloadUri = null
                                startMapDownload(uri)
                            }) {
                                Text(stringResource(R.string.okay))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingDownloadUri = null }) {
                                Text(stringResource(R.string.cancel))
                            }
                        },
                    )
                }

                pendingOverwriteUri?.let { uri ->
                    val mapName = uri.lastPathSegment.orEmpty()
                    AlertDialog(
                        onDismissRequest = { pendingOverwriteUri = null },
                        title = { Text(stringResource(R.string.app_name)) },
                        text = { Text(stringResource(R.string.overwriteMapConfirmation, mapName)) },
                        confirmButton = {
                            TextButton(onClick = {
                                pendingOverwriteUri = null
                                deleteExistingAndDownload(uri)
                            }) {
                                Text(stringResource(R.string.okay))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingOverwriteUri = null }) {
                                Text(stringResource(R.string.cancel))
                            }
                        },
                    )
                }

                if (showCancelDialog) {
                    AlertDialog(
                        onDismissRequest = { showCancelDialog = false },
                        title = { Text(stringResource(R.string.actionCancelDownload)) },
                        text = { Text(stringResource(R.string.cancelDownloadConfirmation)) },
                        confirmButton = {
                            TextButton(onClick = {
                                showCancelDialog = false
                                downloadTask?.cancelDownload()
                            }) {
                                Text(stringResource(R.string.okay))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showCancelDialog = false }) {
                                Text(stringResource(R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    private fun isDownloadInProgress(): Boolean = downloadTask != null

    private fun startMapDownload(downloadMapUri: Uri) {
        val dirName = Instance.getInstance(this).userPreferences.offlineMapDirectoryName ?: return
        val mapDirectoryUri = Uri.parse(dirName)
        val mapDirectoryFile = DocumentFile.fromTreeUri(this, mapDirectoryUri) ?: return
        val mapName = downloadMapUri.lastPathSegment ?: return

        Thread {
            val existingFile = mapDirectoryFile.findFile(mapName)
            runOnUiThread {
                if (existingFile != null) {
                    pendingOverwriteUri = downloadMapUri
                } else {
                    beginDownload(mapDirectoryFile, downloadMapUri, mapName)
                }
            }
        }.start()
    }

    private fun deleteExistingAndDownload(downloadMapUri: Uri) {
        val dirName = Instance.getInstance(this).userPreferences.offlineMapDirectoryName ?: return
        val mapDirectoryUri = Uri.parse(dirName)
        val mapDirectoryFile = DocumentFile.fromTreeUri(this, mapDirectoryUri) ?: return
        val mapName = downloadMapUri.lastPathSegment ?: return
        Thread {
            mapDirectoryFile.findFile(mapName)?.delete()
            runOnUiThread {
                beginDownload(mapDirectoryFile, downloadMapUri, mapName)
            }
        }.start()
    }

    private fun beginDownload(mapDirectoryFile: DocumentFile, downloadMapUri: Uri, mapName: String) {
        progressPercent = 0
        statusMessage = getString(R.string.downloading) + "... 0%"
        isDownloading = true
        Thread {
            val targetFile = mapDirectoryFile.createFile("application/binary", mapName)
            runOnUiThread {
                if (targetFile == null) {
                    isDownloading = false
                    statusMessage = getString(R.string.downloadFailed)
                    return@runOnUiThread
                }
                downloadTask = DownloadTask(this, downloadMapUri, targetFile.uri).also {
                    it.start()
                }
            }
        }.start()
    }

    private fun updateProgress(percent: Int) {
        progressPercent = percent
        statusMessage = getString(R.string.downloading) + "... $percent%"
    }

    private fun downloadEnded(success: Boolean, canceled: Boolean) {
        val targetMapUri = downloadTask?.targetMapUri
        downloadTask = null
        isDownloading = false
        progressPercent = 100

        if (canceled) {
            if (targetMapUri != null) {
                DocumentFile.fromSingleUri(this, targetMapUri)?.delete()
            }
            Toast.makeText(this, R.string.downloadCanceled, Toast.LENGTH_LONG).show()
            finish()
            return
        }

        @StringRes val message = if (success) R.string.downloadSuccess else R.string.downloadFailed
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        statusMessage = getString(message)
    }

    private class DownloadTask(
        activity: DownloadMapsActivity,
        private val downloadMapUri: Uri,
        val targetMapUri: Uri,
    ) : Thread() {
        private val ref = WeakReference(activity)
        private var contentLength: Long = -1
        private var success = false
        @Volatile
        private var canceled = false

        private var lastPercent = -1

        private fun publishProgress(progress: Long) {
            val activity = ref.get() ?: return
            if (contentLength > 0) {
                val pct = (progress * 100 / contentLength).toInt().coerceIn(0, 100)
                if (pct != lastPercent) {
                    lastPercent = pct
                    activity.runOnUiThread { activity.updateProgress(pct) }
                }
            }
        }

        private fun end() {
            val activity = ref.get() ?: return
            activity.runOnUiThread { activity.downloadEnded(success, canceled) }
        }

        override fun run() {
            var input: InputStream? = null
            var output: OutputStream? = null
            var connection: HttpURLConnection? = null
            var bytesWritten = 0L
            try {
                val url = URL(downloadMapUri.toString())
                connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    connect()
                }
                contentLength = connection.contentLengthLong
                input = connection.inputStream
                output = ref.get()?.contentResolver?.openOutputStream(targetMapUri)
                    ?: throw IOException("Failed to open output stream for $targetMapUri")

                val data = ByteArray(8192)
                var count: Int
                while (input.read(data).also { count = it } != -1) {
                    if (canceled) {
                        end()
                        return
                    }
                    output.write(data, 0, count)
                    bytesWritten += count
                    publishProgress(bytesWritten)
                }
                output.flush()
                success = true
            } catch (e: Exception) {
                Log.e("DownloadMaps", "Download failed", e)
            } finally {
                try {
                    output?.close()
                } catch (_: IOException) {
                }
                try {
                    input?.close()
                } catch (_: IOException) {
                }
                connection?.disconnect()
            }
            end()
        }

        fun cancelDownload() {
            canceled = true
        }
    }
}
