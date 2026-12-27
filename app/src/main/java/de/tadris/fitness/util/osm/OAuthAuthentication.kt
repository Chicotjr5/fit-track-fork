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

package de.tadris.fitness.util.osm

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import java.security.MessageDigest
import java.security.SecureRandom
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import com.github.scribejava.core.builder.ScopeBuilder
import com.github.scribejava.core.builder.ServiceBuilder
import com.github.scribejava.core.builder.api.DefaultApi20
import com.github.scribejava.core.oauth.OAuth20Service
import de.tadris.fitness.BuildConfig
import de.tadris.fitness.R
import de.tadris.fitness.ui.FitoTrackActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.concurrent.thread

object OsmApi : DefaultApi20() {
    override fun getAccessTokenEndpoint(): String {
        return "https://www.openstreetmap.org/oauth2/token"
    }

    override fun getAuthorizationBaseUrl(): String {
        return "https://www.openstreetmap.org/oauth2/authorize"
    }
}

class OAuthAuthentication : FitoTrackActivity() {

    lateinit var preferences : SharedPreferences

    private val isOAuthConfigured: Boolean
        get() = BuildConfig.OSM_CLIENT_ID.isNotBlank() && BuildConfig.OSM_CLIENT_SECRET.isNotBlank()

    private val oauthService: OAuth20Service by lazy {
        ServiceBuilder(BuildConfig.OSM_CLIENT_ID)
            .apiSecret(BuildConfig.OSM_CLIENT_SECRET)
            .defaultScope(
                ScopeBuilder()
                    .withScope("read_gpx")
                    .withScope("write_gpx")
            )
            .callback(BuildConfig.OSM_REDIRECT_URI)
            .build(OsmApi)
    }

    interface Listener {
        fun authenticationFailed()
        fun authenticationComplete()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferences = this.getSharedPreferences("osm_oauth", MODE_PRIVATE)

        if (!isOAuthConfigured) {
            Toast.makeText(
                this,
                "OpenStreetMap OAuth2 is not configured in this build (set OSM_CLIENT_ID in gradle.properties).",
                Toast.LENGTH_LONG
            ).show()
            setResult(RESULT_CANCELED)
            finishAndReset()
            return
        }

        val token = preferences.getString("accessToken", null)
        if (token == null) {
            if (intent?.data != null) {
                handleIntent(intent)
            } else {
                val b = !preferences.getBoolean("showingCustomTab", false)
                if (b) {
                    val url = getAuthorizationUrl()
                    val customTabsIntent = CustomTabsIntent.Builder().build()
                    customTabsIntent.intent.addFlags(Intent.FLAG_ACTIVITY_NO_HISTORY)
                    customTabsIntent.launchUrl(this, url.toUri())
                    preferences.edit {
                        putBoolean("showingCustomTab", true)
                    }
                } else {
                    setResult(RESULT_CANCELED)
                    finish()
                }
            }
        } else {
            setResult(RESULT_OK)
            finishAndReset()
        }
    }

    override fun onResume() {
        super.onResume()
        val token = preferences.getString("accessToken", null)
        if (token != null) {
            setResult(RESULT_OK)
            finishAndReset()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!isOAuthConfigured || intent.data == null) {
            setResult(RESULT_CANCELED)
            finishAndReset()
        } else {
            handleIntent(intent)
        }
    }

    private fun handleIntent(intent: Intent) {
        val data = intent.data ?: return
        val expectedUri = BuildConfig.OSM_REDIRECT_URI.toUri()
        if (data.scheme != expectedUri.scheme || data.host != expectedUri.host) {
            setResult(RESULT_CANCELED)
            finishAndReset()
            return
        }

        val expectedState = preferences.getString("oauthState", null)
        val returnedState = data.getQueryParameter("state")
        preferences.edit { remove("oauthState") }
        if (expectedState == null || returnedState == null ||
            !MessageDigest.isEqual(expectedState.toByteArray(), returnedState.toByteArray())
        ) {
            setResult(RESULT_CANCELED)
            finishAndReset()
            return
        }

        val code = data.getQueryParameter("code")
        if (code != null) {
            handleAuthorizationCode(code, object : Listener {
                override fun authenticationComplete() {
                    runOnUiThread {
                        setResult(RESULT_OK)
                        finishAndReset()
                    }
                }

                override fun authenticationFailed() {
                    runOnUiThread {
                        setResult(RESULT_CANCELED)
                        finishAndReset()
                    }
                }
            })
        } else {
            // User denied access
            lifecycleScope.launch {
                // This sleep is important to guarantee that denying access will navigate back to the ShowGpsWorkoutActivity.
                delay(1000)
                setResult(RESULT_CANCELED)
                finish()
            }
        }
    }

    fun finishAndReset() {
        preferences.edit { remove("oauthState") }
        resetCustomTabState(this)
        finish()
    }

    fun handleAuthorizationCode(code: String, listener: Listener) {
        thread {
            try {
                val token = oauthService.getAccessToken(code)
                preferences.edit {
                    putString("accessToken", token.accessToken)
                    putBoolean("authenticated", true)
                }

                listener.authenticationComplete()
            } catch (e: Exception) {
                listener.authenticationFailed()
            }
        }
    }

    private fun getAuthorizationUrl(): String {
        val bytes = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val state = Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        preferences.edit { putString("oauthState", state) }
        return oauthService.getAuthorizationUrl(state)
    }

    companion object {
        private const val TAG = "OAuthAuthentication"

        fun clearAccessToken(ctx: Context) {
            val preferences = ctx.getSharedPreferences("osm_oauth", MODE_PRIVATE)
            preferences.edit {
                remove("accessToken")
                putBoolean("authenticated", false)
            }

            Toast.makeText(ctx, R.string.removedOAuthToken, Toast.LENGTH_SHORT).show()
        }

        fun getAccessToken(ctx: Context): String? {
            val preferences = ctx.getSharedPreferences("osm_oauth", MODE_PRIVATE)
            return preferences.getString("accessToken", null)
        }

        fun resetCustomTabState(ctx: Context) {
            val preferences = ctx.getSharedPreferences("osm_oauth", MODE_PRIVATE)
            preferences.edit {
                putBoolean("showingCustomTab", false)
            }
        }
    }
}
