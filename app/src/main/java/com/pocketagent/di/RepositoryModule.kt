package com.pocketagent.di

import com.pocketagent.data.repo.ChatRepositoryImpl
import com.pocketagent.data.repo.GitHubRepositoryImpl
import com.pocketagent.data.repo.GitRepositoryImpl
import com.pocketagent.data.repo.NetworkRepositoryImpl
import com.pocketagent.data.repo.ProjectRepositoryImpl
import com.pocketagent.data.repo.SettingsRepositoryImpl
import com.pocketagent.agent.AgentLoop
import com.pocketagent.agent.AgentTools
import com.pocketagent.agent.PiAiLlmClient
import com.pocketagent.domain.repo.AgentRunner
import com.pocketagent.domain.repo.AgentToolsPort
import com.pocketagent.domain.repo.ChatRepository
import com.pocketagent.domain.repo.GitHubRepository
import com.pocketagent.domain.repo.GitRepository
import com.pocketagent.domain.repo.LlmClient
import com.pocketagent.domain.repo.NetworkRepository
import com.pocketagent.domain.repo.ProjectRepository
import com.pocketagent.domain.repo.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    abstract fun bindProjectRepository(impl: ProjectRepositoryImpl): ProjectRepository

    @Binds
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    abstract fun bindGitRepository(impl: GitRepositoryImpl): GitRepository

    @Binds
    abstract fun bindChatRepository(impl: ChatRepositoryImpl): ChatRepository

    @Binds
    abstract fun bindGitHubRepository(impl: GitHubRepositoryImpl): GitHubRepository

    @Binds
    abstract fun bindNetworkRepository(impl: NetworkRepositoryImpl): NetworkRepository

    @Binds
    abstract fun bindAgentRunner(impl: AgentLoop): AgentRunner

    @Binds
    abstract fun bindLlmClient(impl: PiAiLlmClient): LlmClient

    @Binds
    abstract fun bindAgentToolsPort(impl: AgentTools): AgentToolsPort
}
