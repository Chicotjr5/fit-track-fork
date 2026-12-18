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

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.tadris.fitness.R
import de.tadris.fitness.ui.theme.FitoTrackTheme
import de.tadris.fitness.util.FitoTrackThemes
import org.apache.commons.io.IOUtils
import java.io.IOException

class ShareFileActivity : AppCompatActivity() {

    companion object {
        @JvmField
        var EXTRA_FILE_URI = "file_uri"

        @JvmField
        var EXTRA_FILE_MIME = "mime_type"
    }

    private lateinit var fileUri: Uri
    private var showDialog by mutableStateOf(true)

    private val saveFileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val target = result.data?.data
        if (result.resultCode == Activity.RESULT_OK && target != null) {
            copyFileSafe(target)
        } else {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        FitoTrackThemes(this).updateDarkModeSetting()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val rawUri = intent.getStringExtra(EXTRA_FILE_URI)
        if (rawUri.isNullOrBlank()) {
            finish()
            return
        }
        val parsedUri = Uri.parse(rawUri)
        if (parsedUri.scheme != android.content.ContentResolver.SCHEME_CONTENT ||
            parsedUri.authority != "$packageName.fileprovider"
        ) {
            finish()
            return
        }
        fileUri = parsedUri

        setContent {
            FitoTrackTheme {
                if (showDialog) {
                    AlertDialog(
                        onDismissRequest = { finish() },
                        title = { Text(stringResource(R.string.shareFile)) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable {
                                            showDialog = false
                                            shareFile()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        text = stringResource(R.string.share),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(MaterialTheme.shapes.medium)
                                        .clickable {
                                            showDialog = false
                                            saveFile()
                                        }
                                        .padding(horizontal = 12.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_save),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Spacer(Modifier.width(16.dp))
                                    Text(
                                        text = stringResource(R.string.save),
                                        style = MaterialTheme.typography.bodyLarge,
                                    )
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = { finish() }) {
                                Text(stringResource(R.string.cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    private fun saveFile() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = getMimeType()
            putExtra(Intent.EXTRA_TITLE, fileUri.lastPathSegment)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                putExtra(
                    DocumentsContract.EXTRA_INITIAL_URI,
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                )
            }
        }
        saveFileLauncher.launch(intent)
    }

    private fun getMimeType(): String {
        return intent.getStringExtra(EXTRA_FILE_MIME) ?: "application/*"
    }

    private fun copyFileSafe(target: Uri) {
        Thread {
            try {
                copyFile(target)
                runOnUiThread {
                    Toast.makeText(this, R.string.savedSuccessfully, Toast.LENGTH_LONG).show()
                    finish()
                }
            } catch (e: IOException) {
                Log.e("Export", "Failed to save file", e)
                runOnUiThread {
                    Toast.makeText(this, R.string.savingFailed, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }.start()
    }

    private fun copyFile(target: Uri) {
        val input = contentResolver.openInputStream(fileUri)
            ?: throw IOException("Source file not found")
        val output = contentResolver.openOutputStream(target)
            ?: throw IOException("Target file not found")
        input.use { src ->
            output.use { dst ->
                IOUtils.copy(src, dst)
            }
        }
    }

    private fun shareFile() {
        val intentShareFile = Intent(Intent.ACTION_SEND).apply {
            setDataAndType(fileUri, contentResolver.getType(fileUri))
            putExtra(Intent.EXTRA_STREAM, fileUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intentShareFile, getString(R.string.shareFile)))
        Log.d("Export", fileUri.toString())
        finish()
    }
}
