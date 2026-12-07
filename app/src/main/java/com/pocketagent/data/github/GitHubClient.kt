package com.pocketagent.data.github

import com.pocketagent.domain.model.GitHubRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Klient GitHub REST (F-11). Tylko /user/repos na razie.
 * Token nigdy nie trafia do logów (interceptor BASIC loguje tylko request line).
 */
@Singleton
class GitHubClient @Inject constructor(
    private val http: OkHttpClient,
    private val json: Json
) {

    companion object {
        private const val API_BASE = "https://api.github.com"
        private const val ACCEPT = "application/vnd.github+json"
    }

    suspend fun listRepos(token: String): List<GitHubRepo> = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$API_BASE/user/repos?per_page=100&sort=updated&affiliation=owner,collaborator")
            .header("Authorization", "Bearer $token")
            .header("Accept", ACCEPT)
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        val response = http.newCall(request).execute()
        response.use {
            when {
                it.code == 401 -> throw com.pocketagent.domain.repo.GitHubRepository.NotAuthorized()
                !it.isSuccessful -> throw com.pocketagent.domain.repo.GitHubRepository.ApiError(it.code)
            }
            val body = it.body?.string().orEmpty()
            parseRepos(body)
        }
    }

    internal fun parseRepos(body: String): List<GitHubRepo> {
        val arr = json.parseToJsonElement(body).jsonArray
        return arr.map { el ->
            val o = el.jsonObject
            GitHubRepo(
                id = o["id"]!!.jsonPrimitive.content.toLong(),
                fullName = o["full_name"]!!.jsonPrimitive.content,
                name = o["name"]!!.jsonPrimitive.content,
                cloneUrl = o["clone_url"]!!.jsonPrimitive.content,
                isPrivate = o["private"]!!.jsonPrimitive.content == "true",
                defaultBranch = o["default_branch"]?.jsonPrimitive?.content ?: "main",
                description = o["description"]?.jsonPrimitive?.content,
                updatedAt = o["updated_at"]?.jsonPrimitive?.content.orEmpty()
            )
        }
    }
}
