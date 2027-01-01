package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class LinkState { NOT_INSTALLED, OUTDATED, SIGNED_OUT, NEEDS_APPROVAL, REVOKED, READY }

class LinkedAccount(
    val state: LinkState,
    val email: String = "",
    val name: String = "",
    val handle: String = "",
    val number: Long = 0L,
    val avatar: ByteArray? = null,
    val bio: String = "",
    val phone: String = "",
    val createdAt: Long = 0L,
)

/**
 * Reads who is signed in from the Goat Account app, the same way Goat Store does, so
 * Goat Community can sign in automatically with that identity. It never hands out
 * passwords or tokens — only the profile fields the Goat Account app chooses to share.
 */
object AccountLink {
    private const val ACCOUNT_PACKAGE = "com.goat.account"
    private const val AUTHORITY = "$ACCOUNT_PACKAGE.provider"

    fun approvalIntent(): Intent = Intent("$ACCOUNT_PACKAGE.action.APPROVE_BACKUP").setPackage(ACCOUNT_PACKAGE)

    /** The account app has no launcher icon, so this is how it is opened. */
    fun manageIntent(): Intent = Intent("$ACCOUNT_PACKAGE.action.MANAGE").setPackage(ACCOUNT_PACKAGE)

    fun isInstalled(context: Context): Boolean =
        context.packageManager.resolveContentProvider(AUTHORITY, 0)?.packageName == ACCOUNT_PACKAGE

    suspend fun read(context: Context): LinkedAccount = withContext(Dispatchers.IO) {
        if (!isInstalled(context)) return@withContext LinkedAccount(LinkState.NOT_INSTALLED)
        val reply = runCatching {
            context.contentResolver.call(Uri.parse("content://$AUTHORITY"), "backup_profile", null, null)
        }.getOrNull()
        val state = when (reply?.getString("state")) {
            null -> LinkState.OUTDATED
            "signed_out" -> LinkState.SIGNED_OUT
            "needs_approval" -> LinkState.NEEDS_APPROVAL
            "revoked" -> LinkState.REVOKED
            else -> LinkState.READY
        }
        LinkedAccount(
            state = state,
            email = reply?.getString("email").orEmpty(),
            name = reply?.getString("display_name").orEmpty(),
            handle = reply?.getString("goat_handle").orEmpty(),
            number = reply?.getLong("user_number") ?: 0L,
            avatar = reply?.getByteArray("avatar"),
            bio = reply?.getString("bio").orEmpty(),
            phone = reply?.getString("phone").orEmpty(),
            createdAt = reply?.getLong("created_at") ?: 0L,
        )
    }
}
