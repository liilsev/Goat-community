package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.example.R
import com.example.data.AccountLink
import com.example.data.SsoTokenResult
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.LocalDrawableAsyncImage
import com.example.ui.components.clearGlassCard
import com.example.ui.theme.LocalGlassTokens
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private sealed interface GoatConnectState {
    data object Checking : GoatConnectState
    data object NotInstalled : GoatConnectState
    data object SignedOut : GoatConnectState
    data object Revoked : GoatConnectState
    data class SignatureMismatch(val message: String) : GoatConnectState
    data class Unavailable(val message: String) : GoatConnectState
    data object Connected : GoatConnectState
}

/**
 * Fallback silent Google sign-in strictly pinned to [expectedEmail] from Goat Account.
 * Never signs into any other Google account and never shows a password prompt.
 */
private suspend fun connectMatchingGoogleAccount(context: Context, expectedEmail: String): Boolean {
    val activity = context.findActivity() ?: return false
    val clientIdResId = context.resources.getIdentifier(
        "default_web_client_id", "string", context.packageName
    )
    if (clientIdResId == 0) return false
    return try {
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(true)
            .setServerClientId(context.getString(clientIdResId))
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val cred = CredentialManager.create(context).getCredential(activity, request).credential
        if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return false
        val google = GoogleIdTokenCredential.createFrom(cred.data)
        if (!google.id.equals(expectedEmail, ignoreCase = true)) return false
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Auth", "Exact-email Google auto-connect failed: ${e.message}")
        false
    }
}

private suspend fun signOutCurrentSession(credentialManager: CredentialManager) {
    withContext(NonCancellable) {
        runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
        Firebase.auth.signOut()
    }
}

/**
 * Connects Goat Community strictly through the active Goat Account session:
 * 1. Primary path: signature-verified Firebase custom token handoff from Goat Account
 *    (silent, zero password, zero picker — works for both Google and email/password accounts).
 * 2. Fallback (only if the SSO token service isn't available yet or signature doesn't match):
 *    silent Google Credential Manager strictly matching the email reported by Goat Account.
 */
private suspend fun connectWithGoatAccount(
    context: Context,
    credentialManager: CredentialManager,
): GoatConnectState {
    if (!AccountLink.isInstalled(context)) {
        if (Firebase.auth.currentUser != null) {
            signOutCurrentSession(credentialManager)
        }
        return GoatConnectState.NotInstalled
    }

    val linked = AccountLink.readOrNull(context)
    val ssoResult = AccountLink.requestAuthToken(context)

    return when (ssoResult) {
        is SsoTokenResult.Ready -> {
            try {
                val existing = Firebase.auth.currentUser
                if (existing == null || existing.uid != ssoResult.uid) {
                    if (existing != null) {
                        signOutCurrentSession(credentialManager)
                    }
                    Firebase.auth.signInWithCustomToken(ssoResult.customToken).await()
                }
                val signedInUser = Firebase.auth.currentUser
                if (signedInUser != null &&
                    signedInUser.displayName.isNullOrBlank() &&
                    ssoResult.displayName.isNotBlank()
                ) {
                    runCatching {
                        signedInUser.updateProfile(
                            UserProfileChangeRequest.Builder()
                                .setDisplayName(ssoResult.displayName)
                                .build(),
                        ).await()
                    }
                }
                GoatConnectState.Connected
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Auth", "Custom token sign-in failed: ${e.message}")
                GoatConnectState.Unavailable(
                    e.localizedMessage ?: "Could not finish connecting with Goat Account.",
                )
            }
        }

        SsoTokenResult.SignedOut -> {
            if (Firebase.auth.currentUser != null) {
                signOutCurrentSession(credentialManager)
            }
            GoatConnectState.SignedOut
        }

        SsoTokenResult.Revoked -> {
            if (Firebase.auth.currentUser != null) {
                signOutCurrentSession(credentialManager)
            }
            GoatConnectState.Revoked
        }

        is SsoTokenResult.SignatureMismatch -> {
            if (linked != null && linked.isActive && linked.email.isNotBlank()) {
                val existingEmail = Firebase.auth.currentUser?.email
                if (!existingEmail.isNullOrBlank() && existingEmail.equals(linked.email, ignoreCase = true)) {
                    return GoatConnectState.Connected
                }
                if (connectMatchingGoogleAccount(context, linked.email)) {
                    return GoatConnectState.Connected
                }
            }
            if (Firebase.auth.currentUser != null) {
                signOutCurrentSession(credentialManager)
            }
            GoatConnectState.SignatureMismatch(ssoResult.message)
        }

        SsoTokenResult.Unavailable,
        is SsoTokenResult.Error,
        -> {
            if (linked == null || !linked.isActive) {
                if (linked != null && !linked.isActive && Firebase.auth.currentUser != null) {
                    signOutCurrentSession(credentialManager)
                }
                return GoatConnectState.SignedOut
            }
            val existingEmail = Firebase.auth.currentUser?.email
            if (linked.email.isNotBlank() &&
                !existingEmail.isNullOrBlank() &&
                existingEmail.equals(linked.email, ignoreCase = true)
            ) {
                return GoatConnectState.Connected
            }
            if (linked.email.isNotBlank() && connectMatchingGoogleAccount(context, linked.email)) {
                return GoatConnectState.Connected
            }
            val detail = when (ssoResult) {
                is SsoTokenResult.Error -> ssoResult.message
                else -> "Update Goat Account to enable automatic passwordless sign-in, then tap Retry."
            }
            GoatConnectState.Unavailable(detail)
        }
    }
}

fun openGoatAccount(context: Context): Boolean = runCatching {
    context.startActivity(AccountLink.manageIntent())
    true
}.getOrDefault(false)

fun signOutFromCapra(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var connectState by remember { mutableStateOf<GoatConnectState>(GoatConnectState.Checking) }
    var actionError by remember { mutableStateOf<String?>(null) }
    var checkTrigger by remember { mutableIntStateOf(0) }
    var shouldRecheckOnResume by remember { mutableStateOf(false) }

    LaunchedEffect(checkTrigger) {
        connectState = GoatConnectState.Checking
        actionError = null
        val result = connectWithGoatAccount(context, credentialManager)
        connectState = result
        if (result == GoatConnectState.Connected) {
            onAuthSuccess()
        }
    }

    // Re-check automatically when returning from the Goat Account app after signing in or enabling access.
    LifecycleResumeEffect(Unit) {
        if (shouldRecheckOnResume) {
            checkTrigger++
        }
        onPauseOrDispose {
            shouldRecheckOnResume = true
        }
    }

    val tokens = LocalGlassTokens.current

    Box(modifier = Modifier.fillMaxSize()) {
        GlassAmbientBackdrop()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        LocalDrawableAsyncImage(
                            resId = R.drawable.img_goat_hub_hero_1798720983028,
                            contentDescription = stringResource(R.string.cd_hero_pasture),
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(28.dp))
                                .border(
                                    1.2.dp,
                                    Brush.linearGradient(
                                        colors = listOf(
                                            tokens.specularBorderTop,
                                            tokens.specularBorderMid,
                                            tokens.specularBorderBottom,
                                        ),
                                    ),
                                    RoundedCornerShape(28.dp),
                                ),
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .size(70.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .border(2.5.dp, tokens.specularBorderTop, RoundedCornerShape(20.dp)),
                        ) {
                            LocalDrawableAsyncImage(
                                resId = R.drawable.img_goat_hub_icon_1798720981055,
                                contentDescription = stringResource(R.string.cd_app_logo),
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Text(
                        text = stringResource(R.string.sign_in_headline),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = stringResource(R.string.sign_in_subtitle),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clearGlassCard(shape = RoundedCornerShape(24.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            FeatureRow(
                                icon = Icons.Rounded.PhotoCamera,
                                tint = MaterialTheme.colorScheme.secondary,
                                bg = MaterialTheme.colorScheme.secondaryContainer,
                                title = "App Feed & Screenshots",
                                subtitle = "Show off setups from Goated TV, Keyboard & Browser.",
                            )
                            FeatureRow(
                                icon = Icons.Rounded.MenuBook,
                                tint = MaterialTheme.colorScheme.primary,
                                bg = MaterialTheme.colorScheme.primaryContainer,
                                title = "Tips, Guides & Updates",
                                subtitle = "Browse guides for every app in the Goat suite.",
                            )
                            FeatureRow(
                                icon = Icons.Rounded.Forum,
                                tint = MaterialTheme.colorScheme.tertiary,
                                bg = MaterialTheme.colorScheme.tertiaryContainer,
                                title = "Q&A & Feature Ideas",
                                subtitle = "Ask questions and help shape what launches next.",
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val bannerMessage = actionError ?: when (val s = connectState) {
                        is GoatConnectState.SignatureMismatch -> s.message
                        is GoatConnectState.Unavailable -> s.message
                        else -> null
                    }
                    if (!bannerMessage.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = bannerMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    val openAccountClick = {
                        actionError = null
                        if (!openGoatAccount(context)) {
                            actionError = "Could not open Goat Account on this device."
                        }
                    }

                    when (connectState) {
                        GoatConnectState.Checking,
                        GoatConnectState.Connected,
                        -> {
                            Button(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("goat_account_connecting"),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Connecting with Goat Account...", style = MaterialTheme.typography.labelLarge)
                            }
                        }

                        GoatConnectState.NotInstalled -> {
                            Text(
                                text = "Goat Community connects only through the Goat Account app. " +
                                    "Install it, sign in there, then come back — no password needed here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = { checkTrigger++ },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("goat_account_retry_button"),
                            ) {
                                Text(
                                    text = "I installed it — Retry",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        GoatConnectState.SignedOut -> {
                            Text(
                                text = "No account is signed in on Goat Account yet. " +
                                    "Connect your account there and Goat Community will sign in automatically.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = openAccountClick,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("open_goat_account_button"),
                            ) {
                                Text(
                                    text = "Open Goat Account",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = { checkTrigger++ }) {
                                Text("I signed in — Retry")
                            }
                        }

                        GoatConnectState.Revoked -> {
                            Text(
                                text = "Access for Goat Community is turned off in Goat Account. " +
                                    "Re-enable it under Connected Apps to auto-connect again.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = openAccountClick,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("open_goat_account_button"),
                            ) {
                                Text(
                                    text = "Open Goat Account",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = { checkTrigger++ }) {
                                Text("Retry")
                            }
                        }

                        is GoatConnectState.SignatureMismatch,
                        is GoatConnectState.Unavailable,
                        -> {
                            Button(
                                onClick = { checkTrigger++ },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("goat_account_retry_button"),
                            ) {
                                Text(
                                    text = "Retry Connection",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(onClick = openAccountClick) {
                                Text("Open Goat Account")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Powered by your connected Goat Account — no separate password required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    title: String,
    subtitle: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
