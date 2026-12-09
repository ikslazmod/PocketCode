package com.pocketagent.data.git

import com.pocketagent.domain.model.PullOutcome
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.MergeResult
import org.eclipse.jgit.api.Status
import org.eclipse.jgit.lib.PersonIdent
import org.eclipse.jgit.merge.MergeStrategy
import org.eclipse.jgit.transport.RemoteRefUpdate
import org.eclipse.jgit.transport.URIish
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wrapper JGit (F-16): lokalne operacje git bez roota.
 * Token nigdy nie trafia do argumentów procesu — tylko do CredentialsProvider.
 */
@Singleton
class GitClient @Inject constructor() {

    companion object {
        const val DEFAULT_AUTHOR_NAME = "PocketCode"
        const val DEFAULT_AUTHOR_EMAIL = "pocketcode@localhost"
    }

    fun open(projectDir: File): Git = Git.open(projectDir)

    fun status(projectDir: File): Status = open(projectDir).status().call()

    fun isRepo(projectDir: File): Boolean = File(projectDir, ".git").exists()

    fun getRemoteUrl(projectDir: File, remote: String = "origin"): String? =
        open(projectDir).repository.config.getString("remote", remote, "url")

    /** Dodaje remote albo podmienia URL istniejącego. Zapis do .git/config. */
    fun setRemote(projectDir: File, remote: String, url: String) {
        val git = open(projectDir)
        val config = git.repository.config
        if (config.getString("remote", remote, "url") == null) {
            git.remoteAdd().setName(remote).setUri(URIish(url)).call()
        } else {
            config.setString("remote", remote, "url", url)
            config.save()
        }
    }

    fun init(projectDir: File): Git {
        if (!isRepo(projectDir)) {
            // GitHub używa 'main' jako domyślnego brancha — nie tworzymy 'master'.
            Git.init().setDirectory(projectDir).setInitialBranch("main").call()
        }
        return open(projectDir)
    }

    fun addAll(projectDir: File) {
        open(projectDir).add().addFilepattern(".").call()
    }

    fun commit(projectDir: File, message: String) {
        // JGit wymaga tożsamości autora/committera; bez niej rzuca wyjątek z pustym message.
        val identity = PersonIdent(DEFAULT_AUTHOR_NAME, DEFAULT_AUTHOR_EMAIL)
        open(projectDir).commit()
            .setMessage(message)
            .setAuthor(identity)
            .setCommitter(identity)
            .call()
    }

    fun push(projectDir: File, remote: String = "origin", token: String, username: String) {
        val results = open(projectDir).push()
            .setRemote(remote)
            .setCredentialsProvider(UsernamePasswordCredentialsProvider(username, token))
            .call()
        // JGit nie rzuca przy odrzuconym pushu — status trzeba sprawdzić w wynikach.
        val failures = results.flatMap { result ->
            result.remoteUpdates.mapNotNull { update ->
                if (update.status == RemoteRefUpdate.Status.OK ||
                    update.status == RemoteRefUpdate.Status.UP_TO_DATE
                ) null
                else "${update.remoteName}: ${update.status}" +
                    (result.messages.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "")
            }
        }
        if (failures.isNotEmpty()) {
            throw IOException("Push odrzucony przez remote: ${failures.joinToString("; ")}")
        }
    }

    /**
     * `git pull` odpowiednik: fetch z [remote] i merge `origin/<bieżący branch>`
     * do HEAD. Bez tokena działa dla publicznych repo; przy prywatnym JGit
     * zwróci błąd uwierzytelnienia. Konflikty = wyjątek z listą plików
     * (nie zostawiamy cichego, połowicznie scalonego drzewa bez śladu w UI).
     */
    fun pull(
        projectDir: File,
        remote: String = "origin",
        token: String?,
        username: String = "x-access-token"
    ): PullOutcome {
        val git = open(projectDir)
        val branch = git.repository.branch
            ?: throw IOException("Brak bieżącego brancha (puste repozytorium?)")
        val fetch = git.fetch().setRemote(remote)
        if (!token.isNullOrBlank()) {
            fetch.setCredentialsProvider(UsernamePasswordCredentialsProvider(username, token))
        }
        fetch.call()
        val remoteRef = git.repository.resolve("refs/remotes/$remote/$branch")
            ?: throw IOException("Brak zdalnego brancha $remote/$branch — najpierw push albo clone")
        val result = git.merge()
            .include(remoteRef)
            .setStrategy(MergeStrategy.RECURSIVE)
            .setMessage("PocketCode: pull $remote/$branch")
            .call()
        return when (result.mergeStatus) {
            MergeResult.MergeStatus.ALREADY_UP_TO_DATE -> PullOutcome.UP_TO_DATE
            MergeResult.MergeStatus.FAST_FORWARD, MergeResult.MergeStatus.MERGED -> PullOutcome.UPDATED
            else -> throw IOException(
                "Pull zakończony konfliktem (${result.mergeStatus}): " +
                    result.conflicts?.keys?.joinToString(", ").orEmpty()
            )
        }
    }

    fun clone(url: String, destDir: File, token: String?, username: String = "x-access-token") {
        val cmd = Git.cloneRepository()
            .setURI(url)
            .setDirectory(destDir)
            .setCloneAllBranches(false)
        if (token != null) {
            cmd.setCredentialsProvider(UsernamePasswordCredentialsProvider(username, token))
        }
        cmd.call().close()
    }
}
