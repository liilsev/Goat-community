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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.example.R
import com.example.data.AccountLink
import com.example.data.LinkedAccount
import com.example.ui.components.GlassAmbientBackdrop
import com.example.ui.components.LocalDrawableAsyncImage
import com.example.ui.components.clearGlassCard
import com.example.ui.theme.LocalGlassTokens
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import androidx.lifecycle.compose.LifecycleResumeEffect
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

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientIdResId = context.resources.getIdentifier(
        "default_web_client_id", "string", context.packageName
    )
    if (clientIdResId == 0) {
        onUnauthenticated()
        return
    }
    val clientId = context.getString(clientIdResId)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Connects Goat Community to the account the Goat Account app has, when that is a
 * Google account. Returns false when it could not (e.g. an email/password account, or
 * the on-device account doesn't match what Goat Account reports) so the caller can fall
 * back to the normal sign-in screen.
 */
private suspend fun connectGoogleAccount(context: Context, email: String): Boolean {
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
        // Never sign in a different account than the one Goat Account shows.
        if (!google.id.equals(email, ignoreCase = true)) return false
        Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null)).await()
        true
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("Auth", "Automatic connect with Goat Account failed: ${e.message}")
        false
    }
}

/**
 * Tries, in order: the account the Goat Account app already has signed in (so Goat
 * Community connects automatically when that app is installed and signed in), then a
 * silent Google credential already authorized on this device, and finally gives up so
 * the caller can show the manual sign-in button.
 */
private suspend fun attemptGoatAccountThenSilentSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onGoatAccountStatus: (installed: Boolean, account: LinkedAccount?) -> Unit,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val installed = AccountLink.isInstalled(context)
    val linked = if (installed) AccountLink.read(context) else null
    onGoatAccountStatus(installed, linked)
    if (linked != null && linked.isActive && linked.email.isNotBlank() &&
        connectGoogleAccount(context, linked.email)
    ) {
        onAuthSuccess()
        return
    }
    attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = onAuthSuccess,
        onUnauthenticated = onUnauthenticated,
        scope = scope,
    )
}

/**
 * Signs into the same account Goat Account already has, with its password — the only
 * sign-in path left once Goat Account is detected and isn't a Google account.
 */
private fun signInWithGoatAccountPassword(
    email: String,
    password: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
) {
    scope.launch {
        runCatching { Firebase.auth.signInWithEmailAndPassword(email, password).await() }
            .onSuccess { onAuthSuccess() }
            .onFailure { onAuthError(it.localizedMessage ?: "Could not sign in. Check the password and try again.") }
    }
}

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
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isAutoChecking by remember { mutableStateOf(true) }
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var goatAccountInstalled by remember { mutableStateOf(false) }
    var goatAccountActive by remember { mutableStateOf<LinkedAccount?>(null) }
    var password by remember { mutableStateOf("") }
    var checkTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(checkTrigger) {
        isAutoChecking = true
        errorMessage = null
        attemptGoatAccountThenSilentSignIn(
            context = context,
            credentialManager = credentialManager,
            scope = scope,
            onGoatAccountStatus = { installed, account ->
                goatAccountInstalled = installed
                goatAccountActive = account?.takeIf { it.isActive }
            },
            onAuthSuccess = {
                isAutoChecking = false
                onAuthSuccess()
            },
            onUnauthenticated = { isAutoChecking = false },
        )
    }

    // Re-checks when coming back from the Goat Account app (e.g. after signing in there).
    LifecycleResumeEffect(Unit) {
        checkTrigger++
        onPauseOrDispose {}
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
                // Sleek overlapping hero artwork + rounded glass-rimmed brand emblem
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
                                    )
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
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                when {
                    isAutoChecking -> {
                        Button(
                            onClick = {},
                            enabled = false,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth().height(54.dp),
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

                    !goatAccountInstalled -> {
                        Text(
                            text = "Goat Community signs in through the Goat Account app." +
                                " Install it, sign in there, then come back.",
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
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                        ) { Text("I installed it \u2014 Retry") }
                    }

                    goatAccountActive == null -> {
                        Text(
                            text = "Goat Account is installed but nobody is signed in there yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = { context.startActivity(AccountLink.manageIntent()) },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.fillMaxWidth().height(54.dp),
                        ) { Text("Open Goat Account") }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { checkTrigger++ }) { Text("I signed in \u2014 Retry") }
                    }

                    else -> {
                        val account = goatAccountActive!!
                        Text(
                            text = "Continue as ${account.name.ifBlank { account.email }}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = account.email,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Goat Account email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Goat Account password") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.fillMaxWidth().testTag("account_password"),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                errorMessage = null
                                isSigningIn = true
                                signInWithGoatAccountPassword(
                                    email = account.email,
                                    password = password,
                                    scope = scope,
                                    onAuthSuccess = {
                                        isSigningIn = false
                                        onAuthSuccess()
                                    },
                                    onAuthError = { msg ->
                                        isSigningIn = false
                                        errorMessage = msg
                                    },
                                )
                            },
                            enabled = !isSigningIn && password.isNotBlank(),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("goat_account_continue_button"),
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text("Signing in...", style = MaterialTheme.typography.labelLarge)
                            } else {
                                Text(
                                    text = "Continue",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        TextButton(onClick = { context.startActivity(AccountLink.manageIntent()) }) {
                            Text("Open Goat Account")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "Only your chosen display name is shown to the community.",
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
