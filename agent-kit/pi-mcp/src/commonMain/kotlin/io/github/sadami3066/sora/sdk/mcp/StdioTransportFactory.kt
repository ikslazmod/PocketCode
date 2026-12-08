package io.github.sadami3066.sora.sdk.mcp

fun interface StdioTransportFactory {
    fun create(
        command: String,
        args: List<String>,
        env: Map<String, String>,
        cwd: String?,
    ): McpTransport?
}

expect fun platformStdioTransportFactory(): StdioTransportFactory
