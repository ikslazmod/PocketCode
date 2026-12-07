package com.pocketagent.data.repo

import com.pocketagent.data.github.GitHubClient
import com.pocketagent.data.local.SecurePrefs
import com.pocketagent.domain.model.GitHubRepo
import com.pocketagent.domain.repo.GitHubRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubRepositoryImpl @Inject constructor(
    private val gitHubClient: GitHubClient,
    private val securePrefs: SecurePrefs
) : GitHubRepository {

    override suspend fun listRepos(): List<GitHubRepo> {
        val token = securePrefs.getSecret(SecurePrefs.KEY_GITHUB_TOKEN)
        if (token.isNullOrBlank()) {
            throw GitHubRepository.NotAuthorized()
        }
        return gitHubClient.listRepos(token)
    }
}
