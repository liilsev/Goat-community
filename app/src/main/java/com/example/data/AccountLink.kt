package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** What AccountLink.read found about the Goat Account app on this device. */
class LinkedAccount(
    val isActive: Boolean,
    val email: String = "",
    val name: String = "",
    val handle: String = "",
    val number: Long = 0L,
)

/** The full account details Goat Account shares with approved apps. */
class AccountProfile(
    val displayName: String,
    val handle: String,
    val number: Long,
    val email: String,
    val phone: String,
    val bio: String,
    val createdAt: Long,
    val avatar: ByteArray?,
)

/** Result of requesting a silent Firebase custom token from Goat Account. */
sealed interface SsoTokenResult {
    data class Ready(
        val customToken: String,
        val idToken: String,
        val uid: String,
        val email: String,
        val displayName: String,
        val handle: String,
        val userNumber: Long,
    ) : SsoTokenResult

    data object SignedOut : SsoTokenResult
    data object Revoked : SsoTokenResult
    data class SignatureMismatch(val message: String) : SsoTokenResult
    data object Unavailable : SsoTokenResult
    data class Error(val message: String, val httpCode: Int = 0) : SsoTokenResult
}

/**
 * Reads who is signed in from the Goat Account app's read-only ContentProvider
 * (content://com.goat.account.provider/account) and requests a short-lived Firebase
 * custom token via its signature-verified `sso_custom_token` call() method so Goat
 * Community signs in silently without asking for a password or account picker.
 *
 * Reading the provider requires com.goat.account.permission.READ_ACCOUNT, declared in
 * AndroidManifest.xml, and minting a token requires this APK to be signed with the
 * same signing key as Goat Account.
 */
object AccountLink {
    private const val ACCOUNT_PACKAGE = "com.goat.account"
    private const val AUTHORITY = "$ACCOUNT_PACKAGE.provider"
    private const val METHOD_ISSUE_TOKEN = "sso_custom_token"
    private val ACCOUNT_URI: Uri = Uri.parse("content://$AUTHORITY/account")

    fun isInstalled(context: Context): Boolean =
        context.packageManager.resolveContentProvider(AUTHORITY, 0)?.packageName == ACCOUNT_PACKAGE

    /** Goat Account has no launcher icon — other Goat apps open it this way. */
    fun manageIntent(): Intent = Intent("$ACCOUNT_PACKAGE.action.MANAGE")
        .setPackage(ACCOUNT_PACKAGE)
        .addCategory(Intent.CATEGORY_DEFAULT)

    fun canOpenManageScreen(context: Context): Boolean =
        manageIntent().resolveActivity(context.packageManager) != null

    /**
     * Returns the active linked account, `LinkedAccount(isActive = false)` when Goat Account
     * responded with no active/permitted account (signed out or revoked), or `null` if the
     * provider query itself failed transiently.
     */
    suspend fun readOrNull(context: Context): LinkedAccount? = withContext(Dispatchers.IO) {
        if (!isInstalled(context)) return@withContext LinkedAccount(isActive = false)
        val cursor = runCatching {
            context.contentResolver.query(ACCOUNT_URI, null, null, null, null)
        }.getOrNull() ?: return@withContext null
        cursor.use { c ->
            if (!c.moveToFirst()) return@use LinkedAccount(isActive = false)
            fun col(name: String) = c.getColumnIndex(name).takeIf { it >= 0 }
            val active = col("active")?.let { c.getInt(it) == 1 } ?: false
            if (!active) return@use LinkedAccount(isActive = false)
            LinkedAccount(
                isActive = true,
                email = col("email")?.let { c.getString(it) }.orEmpty(),
                name = col("display_name")?.let { c.getString(it) }.orEmpty(),
                handle = col("goat_handle")?.let { c.getString(it) }.orEmpty(),
                number = col("user_number")?.let { c.getLong(it) } ?: 0L,
            )
        }
    }

    suspend fun read(context: Context): LinkedAccount =
        readOrNull(context) ?: LinkedAccount(isActive = false)

    /**
     * Asks Goat Account for a short-lived Firebase custom token for the currently signed-in user.
     * Never throws; returns a typed [SsoTokenResult].
     */
    suspend fun requestAuthToken(context: Context): SsoTokenResult = withContext(Dispatchers.IO) {
        if (!isInstalled(context)) return@withContext SsoTokenResult.Unavailable
        val bundle = runCatching {
            context.contentResolver.call(ACCOUNT_URI, METHOD_ISSUE_TOKEN, null, null)
        }.getOrNull() ?: return@withContext SsoTokenResult.Unavailable

        when (bundle.getString("state")) {
            "ready" -> {
                val token = bundle.getString("custom_token").orEmpty()
                val uid = bundle.getString("uid").orEmpty()
                if (token.isNotBlank() && uid.isNotBlank()) {
                    val idToken = bundle.getString("id_token").orEmpty()
                    SsoTokenResult.Ready(
                        customToken = token,
                        idToken = idToken,
                        uid = uid,
                        email = bundle.getString("email").orEmpty(),
                        displayName = bundle.getString("display_name").orEmpty(),
                        handle = bundle.getString("goat_handle").orEmpty(),
                        userNumber = bundle.getLong("user_number", 0L),
                    )
                } else {
                    SsoTokenResult.Error("Goat Account returned an empty sign-in token.")
                }
            }
            "signed_out" -> SsoTokenResult.SignedOut
            "revoked" -> SsoTokenResult.Revoked
            "unauthorized_signature" -> SsoTokenResult.SignatureMismatch(
                bundle.getString("error").orEmpty()
                    .ifBlank { "This app build isn't signed with the same key as Goat Account." },
            )
            else -> SsoTokenResult.Error(
                message = bundle.getString("error").orEmpty()
                    .ifBlank { "Could not connect with Goat Account right now." },
                httpCode = bundle.getInt("http_code", 0),
            )
        }
    }

    /** Returns null when Goat Account can't share the profile right now. */
    suspend fun readProfile(context: Context): AccountProfile? = withContext(Dispatchers.IO) {
        if (!isInstalled(context)) return@withContext null
        val bundle = runCatching {
            context.contentResolver.call(ACCOUNT_URI, "backup_profile", null, null)
        }.getOrNull() ?: return@withContext null
        if (bundle.getString("state") != "ready" || !bundle.getBoolean("ok")) return@withContext null
        AccountProfile(
            displayName = bundle.getString("display_name").orEmpty(),
            handle = bundle.getString("goat_handle").orEmpty(),
            number = bundle.getLong("user_number", 0L),
            email = bundle.getString("email").orEmpty(),
            phone = bundle.getString("phone").orEmpty(),
            bio = bundle.getString("bio").orEmpty(),
            createdAt = bundle.getLong("created_at", 0L),
            avatar = bundle.getByteArray("avatar"),
        )
    }
}
