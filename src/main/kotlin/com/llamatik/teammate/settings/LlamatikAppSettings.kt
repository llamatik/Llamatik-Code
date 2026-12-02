package com.llamatik.teammate.settings

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.Service
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.llamatik.teammate.mcp.McpServerConfigService
import com.llamatik.teammate.model.ModelDescriptor
import java.nio.file.Path

@State(name = "LlamatikCodeSettings", storages = [Storage("llamatik_code_settings.xml")])
@Service(Service.Level.APP)
class LlamatikAppSettings : PersistentStateComponent<LlamatikAppSettings.State> {
    data class State(
        var modelPath: String = "",
        var modelIdentifier: String = "",
        var temperature: Double = 0.7,
        var maxTokens: Int = 8192,
        /** Pick context, batch, GPU layers, flash attention and threads for the loaded model and this machine. */
        var autoTune: Boolean = true,
        var contextSize: Int = 16384,
        var numThreads: Int = maxOf(1, Runtime.getRuntime().availableProcessors() / 2),
        var resourceMode: String = "BALANCED",
        var useMmap: Boolean = true,
        var flashAttention: Boolean = false,
        var batchSize: Int = 2048,
        /** Number of model layers to offload to the GPU. 0 = CPU only, -1 = all layers. */
        var gpuLayers: Int = if (System.getProperty("os.name").contains("Mac", ignoreCase = true)) -1 else 0,
        var localOnly: Boolean = true,
        var backendId: String = "llamatik",
        var ignoredDirectories: String = ".git,node_modules,build,out,target,.idea,.gradle,.gradle-cache,__pycache__,.tox,dist,.kotlin,.cxx,.cache,generated,intermediates",
        var projectRules: String = "",
        var autoApply: Boolean = false,
        var maxFileSizeKb: Int = 256,
        var maxContextChars: Int = 40000,
        var maxChangedFiles: Int = 10,
        var downloadedModels: MutableList<String> = mutableListOf(),
        var onboardingCompleted: Boolean = false,
        var unloadModelOnIdle: Boolean = false,
        var trialWarningDismissed: Boolean = false,
        var indexingExcludedFolders: String = ".git,node_modules,build,out,target,.idea,.gradle",
        var agentAutoApprove: Boolean = false,
        var agentAutoBuild: Boolean = true,
        var agentBuildInBackground: Boolean = false,
        var agentAutoFix: Boolean = false,
        var modelStoragePath: String = "",
        var downloadedSkillIds: MutableList<String> = mutableListOf(),
        var activeSkillIds: MutableList<String> = mutableListOf(),
        var customSkillPaths: MutableList<String> = mutableListOf(),
        /** Path to the companion mmproj GGUF file for multimodal/VLM inference. Empty = not configured. */
        var mmprojPath: String = "",
        var downloadedMmprojs: MutableList<String> = mutableListOf(),
        var agentExecutionMode: String = "NORMAL",
        /** MCP server configurations — persisted as flat objects for XmlSerializer compatibility. */
        var mcpServers: MutableList<McpServerConfigService.StoredMcpServer> = mutableListOf(),
        /** Per-tool auto-approval entries: "serverId::toolName" for Pro users. */
        var mcpAutoApprovedTools: MutableList<String> = mutableListOf(),
        // External knowledge / research
        var externalResearchEnabled: Boolean = false,
        var externalResearchAutoUse: Boolean = false,
        var externalResearchShowCitations: Boolean = true,
        var externalResearchPreferredSources: String = "",
        var externalResearchBlockedDomains: String = "",
        var externalResearchSearchProvider: String = "duckduckgo",
        var externalSearchUsedToday: Int = 0,
        var externalSearchCountDate: String = "",
        // Code Health Monitor
        var codeHealthEnabled: Boolean = false,
        var codeHealthMode: String = "OFF",
        var codeHealthRunOn: String = "MANUAL",
        var codeHealthMaxFilesPerScan: Int = 10,
        var codeHealthMaxRuntimeMs: Long = 10_000L,
        var codeHealthMaxModelCallsPerHour: Int = 5,
        var codeHealthLiveSuggestions: Boolean = false,
        var codeHealthTestAwareness: Boolean = true,
        var codeHealthRegressionDetection: Boolean = false,
        var codeHealthDashboard: Boolean = true,
        var codeHealthBeforeCommit: Boolean = false,
        // Autonomous Local Development
        var autonomousLocalDevelopmentEnabled: Boolean = true,
        var enterpriseModeEnabled: Boolean = true,
        var enterpriseDefaultSafetyLevel: String = "APPROVAL_REQUIRED",
        var enterpriseAllowExternalKnowledge: Boolean = false,
        var enterpriseRequirePlanBeforeWrite: Boolean = true,
        var enterpriseRequireDiffBeforeWrite: Boolean = true,
        var enterpriseRequireAuditReport: Boolean = true,
        // Inline completions
        var enableInlineCompletion: Boolean = false,
        var inlineCompletionDebounceMs: Int = 600,
        var inlineCompletionMaxContextChars: Int = 1200,
        var inlineCompletionMaxTokens: Int = 64,
        // Llamatik Server (remote inference)
        /** When true the plugin connects to [serverHost]:[serverPort] and runs inference there instead of locally. */
        var serverEnabled: Boolean = false,
        var serverHost: String = "",
        var serverPort: Int = 8080,
        var serverName: String = "",
        /** Stable random id so the server can recognise the device it approved. Generated on first use. */
        var serverClientId: String = "",
        /** When the server connection is lost, transparently run on the local model (if one is configured). */
        var serverFallbackToLocal: Boolean = true,
        // Review / feedback
        var completedTasksWithChanges: Int = 0,
        var reviewPromptLastShownMs: Long = 0L,
        var reviewPromptDismissedPermanently: Boolean = false,
    )

    private var myState = State()

    override fun getState(): State = myState

    override fun loadState(state: State) {
        this.myState = state
    }

    fun data(): State = myState

    fun storageDir(): Path = Path.of(System.getProperty("user.home"), ".llamatik", "models")

    fun skillsDir(): Path = Path.of(System.getProperty("user.home"), ".llamatik", "skills")

    fun predefinedModels(): List<ModelDescriptor> = listOf(
        ModelDescriptor(
            id = "Qwen3-14B-Q4_K_M",
            displayName = "Qwen3 14B Q4_K_M",
            source = "Hugging Face GGUF",
            description = "Recommended local default for the plugin. Strong reasoning and coding balance for refactors, code understanding, and architecture work.",
        ),
        ModelDescriptor(
            id = "Qwen2.5-Coder-7B-Instruct-Q4_K_M",
            displayName = "Qwen2.5 Coder 7B Q4_K_M",
            source = "Hugging Face GGUF",
            description = "Smaller coding-specialized model for lower RAM usage and fast everyday IntelliJ assistance.",
        ),
        ModelDescriptor(
            id = "Gemma-4-E4B-Q4_K_M",
            displayName = "Gemma 4 E4B Q4_K_M",
            source = "Gemma / Google model distribution",
            description = "Small modern generalist with strong reasoning and useful coding performance for local plugin workflows.",
        ),
        ModelDescriptor(
            id = "DeepSeek-R1-Distill-Qwen-32B-Q4_K_M",
            displayName = "DeepSeek R1 Distill Qwen 32B Q4_K_M",
            source = "Manual local download",
            description = "High-end reasoning-oriented option for larger machines; useful for complex architecture and analysis tasks.",
        ),
    )
}
