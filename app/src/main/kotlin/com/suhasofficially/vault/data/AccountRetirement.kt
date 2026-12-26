package com.suhasofficially.vault.data

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import com.suhasofficially.vault.data.dao.AccountLinks
import com.suhasofficially.vault.data.model.Account
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest

internal data class AccountImpact(
    val account: Account,
    val links: AccountLinks,
    val activeRules: List<String>
) {
    // Legacy Double arithmetic can leave a residue such as 0.1 + 0.2 - 0.3.
    // Never treat a genuine fraction of a cent as a zero balance just because it rounds to zero.
    val zeroBalance get() = kotlin.math.abs(account.balance) < 1e-9
    val canDelete get() = zeroBalance && links == AccountLinks(0, 0, 0, 0, 0, 0, 0, 0) && activeRules.isEmpty()
}

internal class AccountChanged : IllegalStateException()
internal class RecoveryFailed : IllegalStateException()

/** Created only after closing the provider stream and reading back the entire Vault archive. */
internal class VerifiedRecovery private constructor(
    val review: AccountImpact,
    private val uri: Uri,
    private val hash: ByteArray
) {
    fun verify(resolver: ContentResolver) {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = resolver.openInputStream(uri) ?: throw RecoveryFailed()
        input.use {
            val bytes = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val n = it.read(bytes)
                if (n == -1) break
                digest.update(bytes, 0, n)
            }
        }
        if (!MessageDigest.isEqual(hash, digest.digest())) throw RecoveryFailed()
    }

    companion object {
        suspend fun create(review: AccountImpact, resolver: ContentResolver, uri: Uri,
                           write: suspend (OutputStream) -> Unit): VerifiedRecovery {
            val digest = MessageDigest.getInstance("SHA-256")
            val stream = resolver.openOutputStream(uri, "wt") ?: throw RecoveryFailed()
            DigestOutputStream(stream, digest).use { write(it) }
            return VerifiedRecovery(review, uri, digest.digest()).also { it.verify(resolver) }
        }
    }
}

/** Account state and both directions of scheduled transfers share the ledger's Room transaction. */
internal class AccountRetirement(private val db: AppDatabase) {
    private val wallets = db.accountDao()
    private val rules = db.recurringTransactionDao()

    suspend fun inspect(id: String) = AccountImpact(
        wallets.getById(id) ?: throw AccountChanged(), wallets.links(id), rules.activeForAccount(id)
    )

    private suspend fun validate(review: AccountImpact) {
        val id = review.account.id
        if (wallets.getById(id) != review.account || wallets.links(id) != review.links ||
            rules.activeForAccount(id) != review.activeRules) throw AccountChanged()
    }

    suspend fun archive(review: AccountImpact, keepBalance: Boolean, pauseSchedules: Boolean) = db.withTransaction {
        val account = review.account
        require(!account.isArchived && (review.zeroBalance || keepBalance))
        require(review.activeRules.isEmpty() || pauseSchedules)
        validate(review)
        if (review.activeRules.isNotEmpty()) {
            check(rules.pauseForAccount(account.id) == review.activeRules.size)
        }
        check(wallets.setArchived(account.id, true) == 1)
    }

    suspend fun restore(review: AccountImpact) = db.withTransaction {
        require(review.account.isArchived)
        validate(review)
        // Resuming is a separate decision. Do not backfill missed payments on restore.
        check(wallets.setArchived(review.account.id, false) == 1)
    }

    suspend fun checkDeletion(review: AccountImpact) {
        validate(review)
        if (!review.canDelete || db.transactionDao().hasPairedTransfers(review.account.id)) throw AccountChanged()
    }

    suspend fun delete(backup: VerifiedRecovery, resolver: ContentResolver) {
        // A provider may have lost or replaced the file since the user reviewed the backup.
        try {
            backup.verify(resolver)
        } catch (e: java.util.concurrent.CancellationException) {
            throw e
        } catch (_: Exception) {
            throw RecoveryFailed()
        }
        db.withTransaction {
            checkDeletion(backup.review)
            check(wallets.delete(backup.review.account) == 1)
        }
    }
}
