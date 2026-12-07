package com.pocketagent.data.git

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.Status
import org.eclipse.jgit.transport.UsernamePasswordCredentialsProvider
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wrapper JGit (F-16): lokalne operacje git bez roota.
 * Token nigdy nie trafia do argumentów procesu — tylko do CredentialsProvider.
 */
@Singleton
class GitClient @Inject constructor() {

    fun open(projectDir: File): Git = Git.open(projectDir)

    fun status(projectDir: File): Status = open(projectDir).status().call()

    fun isRepo(projectDir: File): Boolean = File(projectDir, ".git").exists()

    fun init(projectDir: File): Git {
        if (!isRepo(projectDir)) Git.init().setDirectory(projectDir).call()
        return open(projectDir)
    }

    fun addAll(projectDir: File) {
        open(projectDir).add().addFilepattern(".").call()
    }

    fun commit(projectDir: File, message: String) {
        open(projectDir).commit().setMessage(message).call()
    }

    fun push(projectDir: File, remote: String = "origin", token: String, username: String) {
        open(projectDir).push()
            .setRemote(remote)
            .setCredentialsProvider(UsernamePasswordCredentialsProvider(username, token))
            .call()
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
