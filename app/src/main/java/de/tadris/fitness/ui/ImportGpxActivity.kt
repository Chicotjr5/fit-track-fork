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

package de.tadris.fitness.ui

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import de.tadris.fitness.R
import de.tadris.fitness.ui.theme.FitoTrackTheme
import de.tadris.fitness.util.FitoTrackThemes
import de.tadris.fitness.util.export.IOHelper
import java.io.File

class ImportGpxViewModel : ViewModel() {

    var isImporting by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set
    var importSucceeded by mutableStateOf(false)
        private set

    private var started = false
    private val mainHandler = Handler(Looper.getMainLooper())

    fun startImport(appContext: Context, uri: Uri) {
        if (started) return
        started = true
        isImporting = true

        Thread {
            try {
                validateImportUri(appContext, uri)
                val stream = appContext.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("Unable to open GPX stream")
                stream.use { input ->
                    IOHelper.GpxImporter.importWorkout(appContext, input)
                }
                mainHandler.post {
                    isImporting = false
                    importSucceeded = true
                }
            } catch (e: SecurityException) {
                Log.e("ImportGpx", "Rejected GPX import URI", e)
                mainHandler.post {
                    isImporting = false
                    errorMessage = appContext.getString(R.string.errorImportFailed)
                }
            } catch (e: Exception) {
                Log.e("ImportGpx", "Import failed", e)
                mainHandler.post {
                    isImporting = false
                    errorMessage = appContext.getString(R.string.errorImportFailed)
                }
            }
        }.start()
    }

    private fun validateImportUri(appContext: Context, uri: Uri) {
        when (uri.scheme) {
            ContentResolver.SCHEME_CONTENT -> {
                val authority = uri.authority
                if (authority != null &&
                    (authority == "${appContext.packageName}.fileprovider" ||
                        authority.startsWith("${appContext.packageName}."))
                ) {
                    throw SecurityException("Access to app's own FileProvider is forbidden")
                }
                return
            }
            ContentResolver.SCHEME_FILE -> {
                val path = uri.path ?: throw SecurityException("Missing file path")
                val targetCanonical = File(path).canonicalPath
                val forbiddenRoots = listOfNotNull(
                    appContext.filesDir?.canonicalPath,
                    appContext.cacheDir?.canonicalPath,
                    appContext.dataDir?.canonicalPath,
                )
                if (forbiddenRoots.any { root -> targetCanonical == root || targetCanonical.startsWith("$root/") }) {
                    throw SecurityException("Access to private app directory is forbidden")
                }
            }
            else -> throw SecurityException("Unsupported URI scheme: ${uri.scheme}")
        }
    }
}

class ImportGpxActivity : AppCompatActivity() {

    private val vm: ImportGpxViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        FitoTrackThemes(this).updateDarkModeSetting()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val file: Uri? = intent.data ?: if (intent.hasExtra(Intent.EXTRA_STREAM)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        } else {
            null
        }

        Log.d("ImportGpx", "Reading file: $file")

        if (file == null) {
            Toast.makeText(this, R.string.fileNotFound, Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        setContent {
            FitoTrackTheme {
                LaunchedEffect(vm.importSucceeded) {
                    if (vm.importSucceeded) {
                        Toast.makeText(this@ImportGpxActivity, R.string.workoutImported, Toast.LENGTH_SHORT).show()
                        startActivity(Intent(this@ImportGpxActivity, MainActivity::class.java))
                        finish()
                    }
                }

                when {
                    vm.isImporting -> {
                        AlertDialog(
                            onDismissRequest = {},
                            title = { Text(stringResource(R.string.importWorkout)) },
                            text = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    CircularProgressIndicator()
                                    Text(stringResource(R.string.importWorkout))
                                }
                            },
                            confirmButton = {},
                        )
                    }
                    vm.errorMessage != null -> {
                        AlertDialog(
                            onDismissRequest = { finish() },
                            title = { Text(stringResource(R.string.error)) },
                            text = {
                                Text(vm.errorMessage ?: stringResource(R.string.errorImportFailed))
                            },
                            confirmButton = {
                                TextButton(onClick = { finish() }) {
                                    Text(stringResource(R.string.okay))
                                }
                            },
                        )
                    }
                }
            }
        }

        vm.startImport(applicationContext, file)
    }
}
