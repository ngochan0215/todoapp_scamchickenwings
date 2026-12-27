package com.scamchickenwings.todoapp.data.calendar

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.tasks.await

/** The answer to asking Google for access to the app's own calendar. */
sealed interface AccessResult {
    data class Granted(val token: String) : AccessResult

    /** The user has to choose an account or allow access: open [consent]. */
    data class NeedsConsent(val consent: PendingIntent) : AccessResult

    data object Cancelled : AccessResult

    /** No Play services, no network, or the app is not set up in Google Cloud. */
    data object Failed : AccessResult
}

/** Google's permission for the app (G06). Tokens live in Play services; the app never stores one. */
interface CalendarAccess {
    suspend fun request(): AccessResult

    /** Reads the answer of the consent screen opened from [AccessResult.NeedsConsent]. */
    fun readConsent(data: Intent?): AccessResult

    /** Forgets a token Google no longer accepts, so the next [request] gets a new one. */
    suspend fun forget(token: String)
}

class GoogleCalendarAccess @Inject constructor(@ApplicationContext context: Context) : CalendarAccess {
    private val client = Identity.getAuthorizationClient(context)

    override suspend fun request(): AccessResult = try {
        val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(APP_CALENDARS))).build()
        client.authorize(request).await().toAccess()
    } catch (e: ApiException) {
        AccessResult.Failed
    }

    override fun readConsent(data: Intent?): AccessResult = try {
        client.getAuthorizationResultFromIntent(data).toAccess()
    } catch (e: ApiException) {
        if (e.statusCode == CommonStatusCodes.CANCELED) AccessResult.Cancelled else AccessResult.Failed
    }

    override suspend fun forget(token: String) {
        try {
            client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
        } catch (e: ApiException) {
            // Still cached: the next call gets a 401 again and asks the user to reconnect
        }
    }

    private fun AuthorizationResult.toAccess(): AccessResult {
        val consent = pendingIntent
        val token = accessToken
        return when {
            hasResolution() && consent != null -> AccessResult.NeedsConsent(consent)
            token != null -> AccessResult.Granted(token)
            else -> AccessResult.Failed
        }
    }

    private companion object {
        /** Only calendars this app created: it cannot read the user's other calendars. */
        const val APP_CALENDARS = "https://www.googleapis.com/auth/calendar.app.created"
    }
}
