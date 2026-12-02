import org.jetbrains.intellij.platform.gradle.extensions.intellijPlatform
import proguard.gradle.ProGuardTask
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        classpath("com.guardsquare:proguard-gradle:7.9.1")
        classpath("org.ow2.asm:asm:9.7")
    }
}

plugins {
    id("java")
    id("org.jetbrains.kotlin.jvm") version "2.3.0"
    id("org.jetbrains.intellij.platform") version "2.16.0"
}

group = "com.llamatik.teammate"
version = "2026.2.0"

// Version of the published com.llamatik:agent-core and agent-backends libraries.
val agentVersion = "1.0.0"

kotlin {
    jvmToolchain(21)
}

repositories {
    //mavenLocal()
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        //intellijIdea("2026.1")
        local("/Applications/Android Studio.app")
        testFramework(org.jetbrains.intellij.platform.gradle.TestFrameworkType.Platform)
        bundledPlugin("com.intellij.java")
        bundledPlugin("org.jetbrains.kotlin")
    }

    // Published from https://github.com/llamatik/Llamatik-Coding-Agent (also home of the CLI and ACP agent).
    implementation("com.llamatik:agent-core:$agentVersion")
    // agent-backends must stay free of coroutines, ktor and serialization: the plugin runs on the IDE's own (older)
    // copies, which the Llamatik network library cannot run on. RemoteBackendOnPlatformTest guards this.
    implementation("com.llamatik:agent-backends:$agentVersion") {
        // The IDE ships its own Gson; bundling a second copy risks classloader conflicts.
        exclude(group = "com.google.code.gson", module = "gson")
    }
    // JmDNS (server discovery) logs through SLF4J, which the IDE does not provide; keep its logging quiet.
    runtimeOnly("org.slf4j:slf4j-nop:2.0.16")
    implementation("com.llamatik:core:2.5.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation(testFixtures("com.llamatik:agent-core:$agentVersion"))
    // The fixtures capability carries the Gradle project name (backends), not the artifactId (agent-backends).
    testImplementation("com.llamatik:agent-backends:$agentVersion") {
        capabilities { requireCapability("com.llamatik:backends-test-fixtures") }
    }
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = "252"
        }
        changeNotes = """
            <h2>2026.2.0 — Llamatik Server, Shared Agent Core &amp; Agent Fixes</h2>

            <h3>Llamatik Server</h3>
            <ul>
                <li><b>Connect to a Llamatik server</b> — new <b>Settings → Tools → Llamatik Code → Llamatik Server</b> page. Agent and chat can run on a server (e.g. the Llamatik app with <i>Share this device</i> on) instead of the local model, with per-device approval and the server's loaded model and capabilities (text / vision / image / audio).</li>
                <li><b>Scan the network</b> — lists the devices sharing a model; select one to connect. Discovery listens on the real LAN interface, so it also works on machines with VPN or tunnel interfaces.</li>
                <li><b>Connection banner</b> — the tool window shows which server is serving requests, and warns when the connection is interrupted or lost.</li>
                <li><b>Automatic fallback and recovery</b> — if the server becomes unreachable the plugin switches back to the local model (configurable) and returns to the server once it answers again.</li>
                <li><b>Resumable generations</b> — if the connection drops mid-generation the request is resumed with no lost or duplicated text; if the server cannot resume, it is restarted or re-run locally.</li>
            </ul>

            <h3>Agent outside the IDE</h3>
            <ul>
                <li>The agent now runs headless: a terminal agent (<code>llamatik</code>) and an Agent Client Protocol agent (<code>llamatik-acp</code>) for Zed, JetBrains, Neovim and other ACP editors. Edits and commands are always confirmed. Developed in the Llamatik Coding Agent repository.</li>
                <li>The plugin now uses the published <code>agent-core</code> and <code>agent-backends</code> libraries. Behavior and UI are unchanged.</li>
            </ul>

            <h3>Fixes</h3>
            <ul>
                <li><b>Command-only tasks keep their answer</b> — "run the tests" now shows the model's answer instead of a generic "completed without a file change".</li>
                <li><b>Edits keep the trailing newline</b> — no more "No newline at end of file" in every diff; new files end with a newline.</li>
                <li><b>Questions keep their answer</b> — prose replies to questions are no longer replaced by a forced write pass, which now applies only to requests that ask for an edit.</li>
                <li><b>No endless agent loop</b> — repeating the same read-only call can no longer run the agent forever.</li>
                <li><b>Forced write pass hardening</b> — a tool call or empty reply can no longer become the content of an edit proposal.</li>
                <li>Thinking is disabled on every agent round, as intended. In the Ask tab, a <code>&lt;/think&gt;</code> tag split across tokens no longer cuts off the reply.</li>
                <li>Secret files at the project root (<code>.env</code>, <code>local.properties</code>, <code>secrets.json</code>, <code>*.keystore</code>) are hidden from the agent like those in subdirectories.</li>
                <li><code>terminal_last_output</code> returns the most recent command's output instead of the slowest.</li>
            </ul>

            <h3>Library</h3>
            <ul>
                <li><b>Llamatik library 2.5.0</b> — handles CPUs without AVX2/FMA/F16C itself; the IDE, CLI and ACP agent share one local inference engine.</li>
            </ul>

            <h2>1.10.0 — Open Access, Build Error Auto-Injection &amp; Model Improvements</h2>

            <h3>Free for Individuals — Organization Subscription</h3>
            <ul>
                <li><b>Free for individual developers</b> — every feature is available with no paywalls. Model selection, multi-task agent, run options, skills, image attachments, inference settings, Code Health modes, External Knowledge (50 searches/day, 10 docs sources, auto-use), MCP auto-approval, and multi-file apply are all unrestricted.</li>
                <li><b>Organization subscription</b> — teams and companies using Llamatik Code can support continued development via the JetBrains Marketplace organization subscription ($15/month or $150/year per seat). No features are gated — subscribing is the right way for organizations to legitimately procure and fund the plugin.</li>
                <li><b>Support ♥ button</b> — the header now has a "Support ♥" button in place of the old Unlock PRO button. It opens a dialog that explains the model and links to the organization subscription, GitHub Sponsors (for individual contributors), and a Marketplace review.</li>
            </ul>

            <h3>Agent — Build Error Auto-Injection</h3>
            <ul>
                <li><b>Automatic file injection from build errors</b> — when you paste a Gradle/KMP build error log, the agent now automatically extracts <code>file:///</code> paths and reads the referenced source files into the system prompt before starting. No need to manually attach files with <code>@filename</code> when fixing build failures.</li>
                <li><b>Modern Gradle error format support</b> — <code>BuildFailureService</code> now recognises the modern <code>e: file:///path.kt:line:col</code> error format used by Kotlin/KMP, in addition to the legacy format. Previously, pasting modern errors incorrectly reported "Build OK".</li>
                <li><b>KMM/Android task allowlist</b> — the terminal allowlist is extended to cover module-qualified Gradle tasks such as <code>./gradlew :shared:compileDebugKotlinAndroid</code>, so the agent can verify the exact failing task rather than a full build.</li>
                <li><b>Specific verify command</b> — the build fix plan now extracts the exact failing task from the build output and uses that as the verify command instead of defaulting to <code>./gradlew build</code>.</li>
            </ul>

            <h3>Chat Panel — Pasted Content Compaction</h3>
            <ul>
                <li><b>Long pasted text is compacted</b> — content over 8 lines or 500 characters is shown as a preview of the first 3 lines followed by a <code>[+N lines]</code> badge in the conversation panel, keeping the chat readable without scrolling through raw build logs.</li>
            </ul>

            <h3>Model Library Improvements</h3>
            <ul>
                <li><b>Multi-part download support</b> — large model files split across multiple URLs can now be downloaded and assembled automatically.</li>
                <li><b>Updated suggested models</b> — the built-in catalog has been refreshed with current recommended models and download URLs.</li>
            </ul>

            <h3>Generation &amp; Backend</h3>
            <ul>
                <li><b>Improved generation reliability</b> — backend service updates for more stable model loading and inference.</li>
                <li><b>Diagnostics improvements</b> — extended diagnostic output to help identify configuration issues.</li>
            </ul>

            <h2>1.9.0 — Statistics, Resource Modes, Qwen 3.6 &amp; Agent Improvements</h2>

            <h3>Usage Statistics</h3>
            <ul>
                <li><b>Statistics settings page</b> — new <b>Settings → Llamatik Code → Statistics</b> page showing total generations, average and longest task times, total generation time, tokens consumed, energy usage, CO₂ avoided vs cloud API, money saved vs cloud API, and most-used model.</li>
                <li><b>Persistent stats</b> — generation counts, durations, and token totals are stored in <code>llamatik_generation_stats.xml</code> in the IDE config directory and survive IDE restarts.</li>
                <li><b>Delete all statistics data</b> — one-click button to clear all recorded statistics.</li>
            </ul>

            <h3>Resource Modes</h3>
            <ul>
                <li><b>Resource Mode selector</b> — new <b>Settings → Llamatik Code → Inference → Resource Mode</b> setting with three options: <b>Balanced</b> (default, caps threads at half the physical cores so the IDE stays responsive), <b>Low</b> (quarter cores, minimum 1 — best for background use), and <b>Full</b> (uses the exact thread count from the Threads setting for maximum throughput).</li>
                <li><b>Thread count defaults to half of physical cores</b> — on fresh installs, the Threads setting now defaults to half the available processors instead of a hard-coded 4, giving a better out-of-the-box experience on both low-end and high-end machines.</li>
            </ul>

            <h3>Qwen 3.6-27B Added as Default Model</h3>
            <ul>
                <li><b>Qwen3.6-27B-Q4_K_M</b> — added to the built-in model catalog as the new default recommended model (Tier 3, 17.1 GB, 20 GB RAM minimum). Excellent balance of reasoning depth and coding quality for demanding local tasks including complex reasoning, large refactors, and agentic workflows.</li>
                <li>Qwen3-14B is no longer the default; it remains in the catalog as a RECOMMENDED Tier 2 option.</li>
            </ul>

            <h3>Agent Improvements</h3>
            <ul>
                <li><b>Session timeout</b> — agent runs are now capped at 20 minutes. If a generation hangs or runs unexpectedly long, the session is cancelled automatically with a clear message.</li>
                <li><b>Accumulated read files</b> — files read by the model across rounds are re-injected into every subsequent round so the model always has the source it already read when it comes time to write.</li>
                <li><b>Write-pass prefill</b> — the assistant turn is pre-filled with the opening of a <code>write_file</code> call on the final round, preventing the model from emitting prose instead of code.</li>
                <li><b>Round token budgets</b> — exploration rounds use a tighter token cap; the full budget is reserved for the write pass so large file content fits in the output.</li>
                <li><b>Round 2 content budget</b> — source re-injection and tool results are budgeted jointly against a shared limit so their combined size never exceeds the backend context cap.</li>
                <li><b>Retry button</b> — a Retry button is now shown after a completed agent task, re-submitting the same prompt for another attempt.</li>
                <li><b>Build in background option</b> — a new Run Options menu in the Agent panel lets you choose between IDE incremental build (default, fast) and background Gradle build for projects that require it. The choice is persisted per project.</li>
                <li><b>Cancel build button</b> — a Cancel Build button is shown during build verification so long Gradle builds can be aborted without leaving the IDE.</li>
            </ul>

            <h3>Tool Call Parser — JSON &amp; Fuzzy Arg Parsing</h3>
            <ul>
                <li><b>JSON arg fallback</b> — the tool call parser now accepts JSON objects (<code>{"query": "…"}</code>) as argument bodies in addition to the canonical XML <code>&lt;arg&gt;</code> format. Handles the common case where Qwen3 and other models emit JSON-style tool calls.</li>
                <li><b>Key-value line fallback</b> — if neither XML nor JSON is recognised, the parser tries <code>key: value</code> line format.</li>
                <li><b>Single positional value fallback</b> — for tools that take a single primary argument, a bare string value is accepted and mapped to the correct argument name automatically.</li>
            </ul>

            <h3>replace_in_file — Fuzzy Matching</h3>
            <ul>
                <li><b>Indent-normalised match</b> — when the exact <code>oldText</code> is not found, the tool now retries after normalising indentation on both sides. Local models frequently hallucinate slightly wrong indentation, causing exact matches to fail; this catches most of those cases.</li>
                <li><b>Trimmed-lines match</b> — a third fallback compares logical lines ignoring all leading/trailing whitespace, catching cases where the model omits or changes blank lines between code blocks.</li>
                <li><b>Clearer error messages</b> — when all three strategies fail, the error now explains exactly why and tells the model to use <code>read_file</code> first, then copy the exact text.</li>
            </ul>

            <h3>Build Verification</h3>
            <ul>
                <li><b>IDE incremental build</b> — build verification now supports triggering a fast IDE incremental Make via <code>CompilerManager</code> in addition to the existing Gradle subprocess mode. IDE build is the new default.</li>
                <li><b>Infrastructure error filtering</b> — <code>[Internal Error]</code> messages (JVM/plugin crashes such as Compose/Kotlin version mismatches) are filtered from the error list before it reaches the autofix model, preventing the model from wasting rounds trying to fix unfixable infrastructure failures.</li>
            </ul>

            <h2>1.8.0 — Autonomous Local Development, Agent Reliability &amp; Library Upgrade</h2>

            <h3>Autonomous Local Development</h3>
            <ul>
                <li><b>Offline Enterprise Pair Programmer</b> — new flagship mode that wraps every agent task in a structured, auditable workflow: gather context → classify risks → plan → patch → verify → audit report. Your source code never leaves the device.</li>
                <li><b>Mission classification</b> — 11 mission types auto-detected from plain-language requests (CODE_REVIEW, REFACTOR, BUG_FIX, FEATURE_IMPLEMENTATION, TEST_GENERATION, DOCUMENTATION, BUILD_FAILURE_REPAIR, ARCHITECTURE_EXPLANATION, DEPENDENCY_UPDATE, SECURITY_AUDIT, PERFORMANCE_ANALYSIS).</li>
                <li><b>Safety levels</b> — APPROVAL_REQUIRED (default), PLAN_ONLY, AUTO_APPLY, FULL_AUTO. Configurable per project.</li>
                <li><b>Risk detection</b> — LOW / MEDIUM / HIGH / CRITICAL risks surfaced in the mission plan before any file is written. CRITICAL risks require explicit user acknowledgement.</li>
                <li><b>Plan-before-write enforcement</b> — agent must produce a mission plan before calling any write tool (default: on).</li>
                <li><b>Diff-before-write enforcement</b> — unified diff shown before every patch is applied (default: on, even in AUTO_APPLY mode).</li>
                <li><b>Audit trail</b> — per-mission metadata log (no raw source code stored), accessible at any time via <code>enterprise_mission_audit</code>.</li>
                <li><b>Rollback instructions</b> — every mission plan includes plain-language rollback steps in the final audit report.</li>
            </ul>

            <h3>Enterprise Pair Programmer Tools (4 new)</h3>
            <ul>
                <li><code>enterprise_mission_create</code> — classify request, detect risks, build the mission plan</li>
                <li><code>enterprise_mission_context</code> — gather git state, code health, diagnostics, and project snapshot</li>
                <li><code>enterprise_mission_audit</code> — return audit trail metadata (never raw source code)</li>
                <li><code>enterprise_mission_report</code> — produce final report and close the mission</li>
            </ul>

            <h3>Context Menu Actions (7 new)</h3>
            <p>All under <b>Llamatik Code → Autonomous Local Development</b> in editor and project-view right-click menus:</p>
            <ul>
                <li>Enterprise Pair Programmer</li>
                <li>Review Current Changes</li>
                <li>Fix Build Failure</li>
                <li>Generate Tests</li>
                <li>Explain Architecture</li>
                <li>Safe Refactor</li>
                <li>Implement Feature</li>
            </ul>

            <h3>Inline Completions (opt-in MVP)</h3>
            <ul>
                <li>Local fill-in-the-middle completions using the same on-device model as the agent.</li>
                <li>Debounced requests (600 ms default) — stale requests cancelled automatically.</li>
                <li>Current-file only; configurable context window (default 1200 chars) and max tokens (default 64).</li>
                <li>Disabled by default — enable at <b>Settings → Llamatik Code → Autonomous Local Development → Enable inline completions</b>.</li>
            </ul>

            <h3>Rating &amp; Feedback</h3>
            <ul>
                <li>After a configurable number of successful tasks that produced file changes, the plugin shows a non-modal prompt to rate the experience and optionally leave feedback on the JetBrains Marketplace.</li>
                <li>Prompt respects a cooldown so it never appears more than once per session window.</li>
                <li>Can be dismissed permanently via a "Don't ask again" option.</li>
            </ul>

            <h3>File Selection Picker</h3>
            <ul>
                <li>The model file picker (load GGUF from disk) now uses IntelliJ's native <code>FileChooser</code> API instead of the Swing <code>JFileChooser</code>. This gives IDE-native look and feel, correct macOS permissions, and reliable filtering to <code>.gguf</code> files on all platforms.</li>
            </ul>

            <h3>Library</h3>
            <ul>
                <li><b>Llamatik library 1.8.0</b> — updated to llama.cpp b9574 with improved KV cache management and full support for Qwen3.6 Mamba-hybrid architecture models.</li>
            </ul>

            <h3>Agent Loop Reliability</h3>
            <ul>
                <li><b>Attached file context respected</b> — when a file is attached via <code>@filename</code> or is the currently open file, the system prompt now explicitly tells the model that the content is already provided. The model no longer wastes rounds calling <code>read_file</code> or <code>search_code</code> on content it already has.</li>
                <li><b>Cross-round read-only dedup</b> — the agent tracks which <code>read_file</code>, <code>search_code</code>, and <code>list_files</code> calls have been executed across all rounds. Duplicate calls return a synthetic "already called" result instantly instead of consuming a round slot. Attached file paths are pre-seeded into the dedup set so the model can never re-fetch them.</li>
                <li><b>Write pass forced when all calls are duplicates</b> — if every tool call in a round is a dedup synthetic result, the agent skips directly to a final write pass (with <code>noThink = true</code>) instead of burning another round on the same blocked calls.</li>
                <li><b>Write pass forced when model writes prose mid-loop</b> — if the model produces plain text instead of a tool call after having read project files, the agent escalates to a final write pass rather than surfacing the prose as the answer.</li>
                <li><b>No thinking on final round</b> — the final round suppresses chain-of-thought so the model's entire token budget goes to the <code>write_file</code> output rather than reasoning.</li>
            </ul>

            <h3>Tag Leak Fixes</h3>
            <ul>
                <li><b>Orphan <code>&lt;/think&gt;</code> no longer visible in responses</b> — when echo-stripping removed a <code>&lt;think&gt;</code> opener mid-block, the matching <code>&lt;/think&gt;</code> could survive and appear in the displayed text. Both <code>stripThinking</code> and <code>cleanForDisplay</code> now explicitly strip bare closing tags.</li>
                <li><b>Orphan <code>&lt;/arg&gt;&lt;/tool_call&gt;</code> XML no longer visible in responses</b> — the <code>&lt;tool_call …&gt;</code> opener pattern was already stripped, but closing tags left behind from completed tool calls were not. Added explicit stripping of <code>&lt;/arg&gt;</code>, <code>&lt;/tool_call&gt;</code>, and <code>&lt;/edit_proposal&gt;</code> orphan tags.</li>
            </ul>

            <h2>1.7.0 — UI Polish, Syntax Highlighting &amp; Free Tier Improvements</h2>

            <h3>Free Tier Improvements</h3>
            <ul>
                <li><b>Multi-file edits unlocked on Free</b> — the agent can now apply changes across multiple files without requiring a Pro subscription. All edit proposals are fully actionable on the Free plan.</li>
                <li><b>Auto-build unlocked on Free</b> — the agent can now automatically trigger a build after applying changes on the Free plan. Auto-approve, auto-fix, and aggressive mode remain Pro-only.</li>
                <li><b>"Fix it automatically" unlocked on Free</b> — the Fix It button now always triggers the full fix flow instead of silently downgrading to "Create plan" on the Free tier.</li>
                <li><b>Max tokens uncapped on Free</b> — the 4,096 token response cap has been removed. Free and Pro users both have access to the full 65,536 token limit.</li>
                <li><b>Context size setting unlocked on Free</b> — free users can now configure context size in Inference Settings. The setting is no longer locked behind Pro.</li>
                <li><b>Skills: 3 active on Free</b> — free users can now activate up to 3 skills simultaneously, up from 1.</li>
                <li><b>External search: 15 searches/day on Free</b> — daily search limit raised from 5 to 15. Pages per task raised from 3 to 5. Docs sources raised from 1 to 3. Results per query raised from 5 to 8.</li>
                <li><b>Image attachments on Free</b> — free users can now attach up to 5 images per session. Previously image attachment was fully blocked on the Free plan.</li>
            </ul>

            <h3>Chat UI Improvements</h3>
            <ul>
                <li><b>Syntax highlighting in code blocks</b> — code blocks in assistant responses now render with full IDE-quality syntax highlighting using IntelliJ's own editor viewer and the active colour scheme. Kotlin, Java, Python, JavaScript, TypeScript, and all other common languages are supported.</li>
                <li><b>Markdown renders on conversation load</b> — persisted assistant messages now correctly render markdown formatting (bold, italic, lists, code blocks) when a conversation is reopened. Previously raw markdown was shown on load.</li>
                <li><b>User message bubble no longer expands to fill the screen</b> — the user prompt bubble now sizes to fit its text content instead of expanding to fill all available vertical space until a response arrives.</li>
                <li><b>Code block height fixed</b> — code blocks in responses no longer expand to fill the remaining panel height; they now size to fit their content.</li>
            </ul>

            <h3>About Dialog</h3>
            <ul>
                <li><b>Discord and X links added</b> — the About dialog now includes a "Join Discord" button and a "Follow on X" button, both opening in the system browser.</li>
            </ul>

            <h3>Inference Settings</h3>
            <ul>
                <li><b>GPU layers default to all layers on macOS</b> — on Apple Silicon, GPU offload now defaults to enabled (all layers) on fresh installs. llama.cpp uses Metal on macOS, making full GPU offload safe and significantly faster. Other platforms still default to CPU-only.</li>
            </ul>

            <h2>1.6.4 — Trial, Agent &amp; Tooling Improvements</h2>

            <h3>Trial &amp; Licensing</h3>
            <ul>
                <li><b>Trial management delegated to the IDE</b> — the plugin no longer maintains its own 30-day counter. Trial period and expiry are now read directly from the JetBrains IDE licensing API (<code>LicensingFacade</code>), making the IDE the single source of truth.</li>
                <li><b>Agent is always available on the free tier</b> — the "Trial expired — Agent requires a subscription" overlay has been removed. Agent features are free; Pro unlocks advanced capabilities within the agent (multi-file edits, higher context, parallel tasks).</li>
                <li><b>Cleaner trial status labels</b> — the status badge now shows <b>Licensed</b>, <b>Trial active</b>, or <b>Free</b> instead of "Expired". The trial warning banner wording has been updated to "Upgrade to Pro to keep Agent features." to make the call to action clear.</li>
            </ul>

            <h3>Bug Fixes</h3>
            <ul>
                <li><b>Large files were silently truncated when read by the agent</b> — when the agent used <code>read_file</code>, the result was cut off mid-file (e.g. stopping at line 299 of a 571-line file) before being forwarded to the model. Two separate causes were found and fixed:</li>
                <li><b>Batch Size was incorrectly used to cap the file budget</b> — Batch Size is a KV-cache inference parameter, not the model context window. Using <code>min(contextSize, batchSize)</code> meant that the default Batch Size of 2 048 could collapse the entire file budget to zero. The budget is now derived from Context Size only, which is the true model context window. With the default Context Size of 16 384, the agent can now read files up to ~1 150 lines (35 chars/line) without truncation.</li>
                <li><b>A hardcoded 4 000-character cap on tool results was overriding the per-file limit</b> — even when the per-result budget was large enough, a second hard cap on the total tool-results block cut off the content. Both caps now scale dynamically with Context Size.</li>
                <li><b>Floor guarantee added</b> — even with a very small Context Size, <code>read_file</code> results are guaranteed at least 8 000 characters (~570 lines), preventing total content loss regardless of settings.</li>
                <li><b><code>search_filenames src/</code> returned "Missing query"</b> — the tool call parser did not recognise the space-separated format (<code>search_filenames src/</code>) that some models emit. A new space-separated fallback parser handles this format for all single-argument tools.</li>
            </ul>

            <h3>Diagnostics</h3>
            <ul>
                <li><b>Richer native library error messages</b> — when the native Llamatik library fails to load, the error now walks the full exception cause chain to surface the root <code>UnsatisfiedLinkError</code> or <code>LinkageError</code> with a direct link to the issue tracker. Previously only the top-level exception message was shown.</li>
            </ul>

            <h2>1.6.3 — Prompt Budget Fix</h2>

            <h3>Bug Fixes</h3>
            <ul>
                <li><b>"Prompt too long" error with Batch Size 8192</b> — reviewing or attaching large files (e.g. via <code>@{path}</code>)</li>
            </ul>

            <h2>1.6.2 — Conversation Context &amp; Inference Settings</h2>

            <h3>Agent Conversation History</h3>
            <ul>
                <li><b>Threaded agent conversations</b> — follow-up prompts in the Agent tab now continue in the same conversation instead of starting a new task. Each completed exchange is frozen into the scroll area above the live response, giving a chat-like history view.</li>
                <li><b>New task only on explicit request</b> — a new task is created only when clicking the <b>+</b> button in the task queue. Submitting a follow-up prompt reuses the current task.</li>
                <li><b>File context persists across turns</b> — if you attach a file in your first prompt, follow-up prompts ("add more tests", "fix that error") automatically inherit the same file context without you needing to re-attach it.</li>
                <li><b>Conversation history sent to model</b> — prior exchanges are included in subsequent agent requests so the model knows which file was being worked on and what was already done.</li>
                <li><b>Meaningful assistant summaries</b> — when the agent writes files, the completed turn records which files were changed, so history is informative for future turns.</li>
            </ul>

            <h3>File Size &amp; Context Budget</h3>
            <ul>
                <li><b>File content limits scale with model settings</b> — the amount of a file sent to the model is now derived from your configured Batch Size, so larger batch sizes unlock larger file reads automatically. Previously files were hard-capped at ~2 000 characters (~50 lines) regardless of settings.</li>
                <li><b>read_file tool results also scale</b> — the agent's <code>read_file</code> tool result budget follows the same dynamic limit, so the model sees the full file content when reading files via tools.</li>
            </ul>

            <h3>Inference Settings</h3>
            <ul>
                <li><b>Batch Size now available on Free tier</b> — the Batch Size setting is no longer restricted to Pro. Free users can now increase it to fix "Prompt too long" errors when working with larger files.</li>
                <li><b>Flash Attention now available on Free tier</b> — Flash Attention is no longer restricted to Pro. Free users with compatible hardware can enable it to reduce VRAM usage.</li>
                <li>Context Size remains the only Pro-exclusive inference setting.</li>
            </ul>

            <h2>1.6.1 — File Access Fixes &amp; Copy/Paste Improvements</h2>

            <h3>Bug Fixes</h3>
            <ul>
                <li><b>Files inside <code>build/</code> directories now readable</b> — explicitly referencing a file (e.g. via <code>@path</code>) inside <code>build/</code>, <code>generated/</code>, or other ignored directories no longer returns "Access denied". The ignore list now applies only to file listing, not to explicit reads.</li>
                <li><b>Absolute path references resolved correctly</b> — using <code>@</code> to attach a file with an absolute path caused a silent "File not found" error. Absolute paths are now handled directly via the local filesystem.</li>
                <li><b>Text selection no longer lost on focus change</b> — selecting text in a chat or agent message bubble and then clicking elsewhere no longer clears the selection highlight, making copy/paste reliable.</li>
            </ul>

            <h3>Improvements</h3>
            <ul>
                <li><b>Right-click context menu on message bubbles</b> — right-clicking any message in the Chat panel shows a popup with <i>Copy</i> (selection), <i>Copy All</i>, and <i>Select All</i>. Works on both user and assistant messages.</li>
                <li><b>Right-click context menu in Agent panel</b> — same context menu is available on the response text, reasoning block, agent trace, and build error areas.</li>
            </ul>

            <h2>1.6.0 — Custom Skills &amp; PyCharm Compatibility</h2>

            <p>This release adds user-defined custom skills and fixes a hard dependency on the Kotlin plugin that prevented the plugin from loading in PyCharm and other non-IntelliJ JetBrains IDEs.</p>

            <h3>Custom Skills</h3>
            <ul>
                <li><b>Add your own skills</b> — a new <b>+ Add Skill</b> button in the Skill Library lets you create custom skills in two ways: paste markdown directly, or download a <code>.md</code> file from a URL.</li>
                <li>Custom skills are saved to <code>~/.llamatik/skills/</code> and persist across IDE restarts.</li>
                <li>The first H1 heading in the markdown becomes the skill name; the first paragraph becomes the description; the full file content is injected into the agent system prompt when the skill is active.</li>
                <li>Custom skills appear in the Skill Library with a <b>Custom</b> badge and a <b>Delete</b> button that removes both the entry and the file from disk after confirmation.</li>
                <li>Custom skills support search, activate/deactivate, and the same Free/Pro activation limits as built-in skills.</li>
                <li>Stale skill paths (files deleted outside the IDE) are pruned automatically on next load.</li>
            </ul>

            <h3>IDE Compatibility Fix</h3>
            <ul>
                <li>Fixed a bug that caused the plugin to fail to load in <b>PyCharm</b>, <b>WebStorm</b>, and other JetBrains IDEs that do not bundle the Kotlin plugin. The Kotlin dependency is now correctly declared as optional with a separate config file (<code>llamatik-kotlin.xml</code>), so Kotlin-specific extensions are only registered when the Kotlin plugin is available.</li>
            </ul>

            <h2>1.5.0 — Code Health Monitor &amp; External Knowledge</h2>

            <p>This release ships two major feature areas: a proactive <b>Code Health Monitor</b> that analyses your codebase in the background and surfaces actionable insights, and <b>Context-Aware External Knowledge</b> that gives the agent the ability to research the web, official docs, and GitHub issues in real time.</p>

            <h3>Code Health Monitor (opt-in)</h3>
            <ul>
                <li>Background static analysis detects long files, TODO/FIXME accumulation, empty catch blocks, and deprecated API usage — no model calls required.</li>
                <li><b>Regression risk detection</b> — analyses git diffs for removed public declarations, deleted tests, dependency changes in Gradle files, removed error handling, and AndroidManifest modifications.</li>
                <li><b>Before-commit review</b> — summarises all staged changes and flags potential regressions before you commit.</li>
                <li><b>Watched areas</b> — pin files, directories, packages, or modules; the monitor prioritises insights for areas you care about most.</li>
                <li><b>Refactor opportunity detection</b> — highlights long functions and repeated catch patterns across the project.</li>
                <li><b>Session context</b> — tracks recent files, branch, and build failures to provide richer, context-aware suggestions.</li>
                <li>14 new agent tools: <code>code_health_status</code>, <code>code_health_refresh</code>, <code>code_health_list_insights</code>, <code>code_health_explain_insight</code>, <code>code_health_create_fix_plan</code>, <code>code_health_ignore_insight</code>, <code>watch_area_add/remove/list</code>, <code>session_context_get/clear</code>, <code>before_commit_review</code>, <code>regression_risk_analyze</code>, <code>refactor_analyze_file</code>.</li>
                <li><b>Settings → Llamatik Code → Code Health Monitor</b> — configure analysis mode, run triggers, budget limits, and notification behaviour.</li>
                <li>Free: LIGHT mode, manual trigger only, up to 5 files per scan, 3 model calls/hour. Pro: BALANCED (30 files, 30 s) and AGGRESSIVE (150 files, 120 s) modes with background scheduling and on-save/idle/before-commit triggers.</li>
            </ul>

            <h3>Context-Aware External Knowledge (opt-in)</h3>
            <ul>
                <li>The agent can now search the web via DuckDuckGo and read pages from official documentation, GitHub issues, and other sources — entirely within the IDE.</li>
                <li><b>Research orchestration</b> — detects research intent (library docs, bug/error, API behaviour, migration, latest version) and plans multi-query searches automatically.</li>
                <li><b>Smart source routing</b> — directs queries to the most relevant source (kotlinlang.org, developer.android.com, developer.apple.com, github.com, etc.) based on query context.</li>
                <li><b>Error research</b> — analyses compiler errors, detects the build tool and framework, and produces a structured fix plan with actionable steps.</li>
                <li><b>Private docs indexing</b> — add up to 10 (Pro) or 1 (Free) custom documentation sources; the indexer keeps them fresh and searchable.</li>
                <li><b>Citations</b> — every answer backed by external content includes structured citations with source type, confidence, and URL.</li>
                <li>16 new agent tools: <code>external_search</code>, <code>external_search_official_docs</code>, <code>external_search_github_issues</code>, <code>external_read_page/pages</code>, <code>research_plan/execute/summarize/route_sources/fix_plan</code>, <code>docs_sources_list/add/index_refresh/search</code>, <code>error_research_analyze/fix</code>.</li>
                <li>New editor action: <b>Search Docs &amp; Web</b> in the right-click context menu.</li>
                <li>Free: 5 searches/day, 3 pages/task, 1 docs source. Pro: 50 searches/day, 10 pages/task, 10 docs sources.</li>
            </ul>

            <h2>1.4.0 — MCP Server Support</h2>

            <p>Llamatik Code is now an IDE-native MCP host. Configure local MCP servers, discover their tools, resources, and prompts, and let the agent call them through the existing tool pipeline — all without leaving IntelliJ.</p>

            <h3>MCP server configuration</h3>
            <ul>
                <li><b>Settings → Llamatik Code → MCP Servers</b> — new dedicated settings page to add, edit, and remove MCP servers.</li>
                <li>Per-server configuration: command, arguments (one per line), environment variables, working directory, enabled toggle, auto-start toggle, and trust level.</li>
                <li><b>Test connection</b> — starts the server, initialises the protocol, lists its tools/resources/prompts, and reports success or failure with a tool count summary.</li>
                <li><b>Refresh tools</b> — re-discovers tools from a running server and updates the agent tool list immediately.</li>
                <li><b>View logs</b> — shows the in-memory stderr log ring buffer for each server.</li>
            </ul>

            <h3>MCP agent tools</h3>
            <ul>
                <li>Six new built-in agent tools: <code>mcp_list_servers</code>, <code>mcp_list_tools</code>, <code>mcp_call_tool</code>, <code>mcp_list_resources</code>, <code>mcp_read_resource</code>, <code>mcp_list_prompts</code>.</li>
                <li>Discovered MCP tools are also bridged into the agent as first-class tools under <code>mcp_&lt;serverName&gt;_&lt;toolName&gt;</code> names, visible in the agent trace like any built-in tool.</li>
                <li>MCP tool calls appear in the "What I tried" trace panel with server name, tool name, duration, and outcome.</li>
            </ul>

            <h3>Approval flow</h3>
            <ul>
                <li>Every MCP tool call shows an approval dialog with server name, tool name, arguments, and a risk level (LOW / MEDIUM / HIGH based on the tool name and description).</li>
                <li>HIGH-risk tools (write, delete, execute, deploy, send, and similar) are never auto-approved unless the user explicitly opts in.</li>
                <li>Free: <b>Allow once</b> or <b>Deny</b> on every call — no persistent rules.</li>
                <li>Pro: additional <b>Allow always for this tool</b> and <b>Allow always for this server</b> options store auto-approval rules that skip future dialogs.</li>
            </ul>

            <h3>Free vs Pro</h3>
            <ul>
                <li><b>Free</b> — one active MCP server; every tool call requires manual approval.</li>
                <li><b>Pro</b> — unlimited active servers; optional per-server and per-tool auto-approval; MCP tools usable in autonomous multi-step agent runs.</li>
            </ul>

            <h3>Security &amp; privacy</h3>
            <ul>
                <li>MCP servers run as local child processes. The UI clearly notes they may access external services.</li>
                <li>Secrets (tokens, passwords, API keys, Authorization headers) are redacted from all logs and trace output before display or storage.</li>
                <li>Broken or crashed MCP servers are isolated — the plugin marks them FAILED and continues normally without affecting any other feature.</li>
            </ul>

            <h2>1.3.0 — Agent Tools, Git Awareness &amp; Advanced Intelligence</h2>

            <p>Expanded the agent tool set significantly and added deep project intelligence features including git context, PSI code insight, codebase rules, model benchmarking, and KMP native diagnostics.</p>

            <h3>New agent tools</h3>
            <ul>
                <li><b>Git tools</b>: <code>git_diff</code>, <code>git_status</code>, <code>git_log</code>, <code>git_blame</code>, <code>git_changed_files</code> — full read-only git context for the agent.</li>
                <li><b>Project index tools</b>: <code>index_search_files</code>, <code>index_search_symbols</code>, <code>index_list_recent</code> — fast symbol and file search powered by the persistent project index.</li>
                <li><b>PSI tools</b>: <code>psi_find_usages</code>, <code>psi_get_type</code>, <code>psi_get_declarations</code> — semantic code insight via IntelliJ's PSI layer.</li>
                <li><b>Rules tools</b>: <code>rules_get</code>, <code>rules_set</code>, <code>rules_clear</code> — read and write persistent codebase rules that the agent follows in every session.</li>
                <li><b>Run config tools</b>: <code>run_config_list</code>, <code>run_config_execute</code> — list and trigger IDE run configurations from inside the agent.</li>
                <li><b>KMP native tools</b>: <code>kmp_diagnose</code>, <code>kmp_fix_plan</code> — detect and plan fixes for Kotlin Multiplatform native compilation issues.</li>
            </ul>

            <h3>Aggressive mode (Pro)</h3>
            <ul>
                <li>New <code>AGGRESSIVE</code> execution mode instructs the agent to apply changes decisively without asking for confirmation on each step.</li>
                <li>Configurable fallback policy: <code>ABORT</code>, <code>RETRY</code>, or <code>ESCALATE</code> when a step fails.</li>
            </ul>

            <h3>Model intelligence</h3>
            <ul>
                <li><b>ModelCapabilityService</b> — detects whether the loaded model supports tool use, long context, code tasks, and instruction following.</li>
                <li><b>ModelBenchmarkService</b> — runs a quick benchmark on the active model and records tokens/second for display in settings.</li>
                <li><b>SmartSearchService</b> — fuzzy file and symbol search with ranking by recency, relevance, and file type.</li>
            </ul>

            <h3>Snapshots &amp; context recovery</h3>
            <ul>
                <li><b>ProjectSnapshotService</b> — captures a full snapshot of open files, recent edits, and context state before an agent run.</li>
                <li><b>ContextRecoveryService</b> — detects mid-session context drift and offers recovery options to restore the agent's context.</li>
            </ul>

            <h2>1.2.0 — Multi-task Agent &amp; Session Management</h2>

            <p>Foundation release that established the core agent workflow, parallel task execution, multi-session chat, and the initial tool ecosystem.</p>

            <h3>Agent &amp; tools</h3>
            <ul>
                <li>Tool-driven agent loop with two LLM passes (plan + execute), safe diff preview, and build verification after each apply.</li>
                <li>Initial built-in tool set: <code>read_file</code>, <code>write_file</code>, <code>list_files</code>, <code>search_code</code>, <code>run_terminal</code>, <code>get_diagnostics</code>, and more.</li>
                <li>Agent trace panel — shows every tool call, argument, result, and duration in the "What I tried" sidebar.</li>
            </ul>

            <h3>Multi-task agent (Pro)</h3>
            <ul>
                <li>Run multiple agent tasks in parallel with a live task queue panel.</li>
                <li>Each task runs on a pooled thread; the UI stays responsive throughout.</li>
            </ul>

            <h3>Multi-session chat</h3>
            <ul>
                <li>Persistent chat session store — conversations survive IDE restarts.</li>
                <li>Chat session list panel — switch between multiple simultaneous conversations.</li>
                <li>Parallel chat sessions in Ask mode.</li>
            </ul>

            <h3>Context actions</h3>
            <ul>
                <li>Right-click editor actions: <b>Ask About Selection</b>, <b>Explain This File</b>, <b>Refactor Selection</b>, <b>Fix Selected Code</b>, <b>Generate Tests</b>, <b>Add Documentation</b>, <b>Edit with Prompt</b>, <b>Explain Failing Build</b>, <b>Explain Current Git Changes</b>.</li>
            </ul>
        """.trimIndent()
    }
    buildSearchableOptions = false
}

tasks {
    withType<JavaCompile> {
        sourceCompatibility = "21"
        targetCompatibility = "21"
    }
}

// The kmm-plugin bundled with Android Studio ships a macOS .framework with a
// Versions/Current → A symlink. If the sandbox is left in a partial state (A missing),
// the IntelliJ Platform plugin's NIO copy fails with "Couldn't follow symbolic link".
// Delete any stale Bridge.framework directories before prepareSandbox runs so they are
// always recreated cleanly from the IDE installation.
tasks.named("prepareSandbox") {
    val sandboxDir = layout.projectDirectory.dir(".intellijPlatform/sandbox").asFile
    doFirst {
        if (sandboxDir.exists()) {
            sandboxDir.walkTopDown()
                .filter { it.name == "Bridge.framework" && it.isDirectory }
                .toList()
                .forEach { it.deleteRecursively() }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

// ── Benchmark task ───────────────────────────────────────────────────────────
// ./gradlew runLlamatikBenchmark                             (skips — no model)
// ./gradlew runLlamatikBenchmark -PbenchmarkModel=scripted   (scripted end-to-end smoke test)
// ./gradlew runLlamatikBenchmark -PbenchmarkModel=/path/to/model.gguf
// ./gradlew runLlamatikBenchmark -PbenchmarkTask=kotlin-simple-fix-001
// ./gradlew runLlamatikBenchmark -PbenchmarkDir=benchmarks/tasks
val runLlamatikBenchmark by tasks.registering(Test::class) {
    description = "Runs the Llamatik Code IDE benchmark suite and writes reports to build/llamatik-benchmark/."
    group = "verification"

    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath

    include("**/LlamatikBenchmarkTest*")

    val taskFilter  = providers.gradleProperty("benchmarkTask").orNull
    val taskDir     = providers.gradleProperty("benchmarkDir").orNull ?: "benchmarks/tasks"
    val modelPath   = providers.gradleProperty("benchmarkModel").orNull

    if (taskFilter != null) systemProperty("benchmarkTask", taskFilter)
    if (modelPath  != null) systemProperty("benchmarkModel", modelPath)
    systemProperty("benchmarkDir", layout.projectDirectory.dir(taskDir).asFile.absolutePath)

    reports {
        junitXml.outputLocation.set(layout.buildDirectory.dir("llamatik-benchmark/junit"))
        html.outputLocation.set(layout.buildDirectory.dir("llamatik-benchmark/html"))
    }
}

// ── Release validation tasks ──────────────────────────────────────────────────
// ./gradlew releaseCheck                       (full gate: tool contracts + agent workflows + verifier)
// ./gradlew toolContractTest                   (tool contract cases only)
// ./gradlew agentWorkflowTest                  (headless agent workflow tests only)
// ./gradlew releaseValidationReport            (generate build/release-validation/results.{json,md})
// ./gradlew releaseCheck -PincludeModelSmoke=true   (also runs optional model smoke tests)

val toolContractTest by tasks.registering(Test::class) {
    description = "Runs tool contract cases from src/test/resources/release/tool-cases/."
    group = "verification"

    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath

    include("**/ToolInventoryTest*", "**/ToolContractTest*")

    reports {
        junitXml.outputLocation.set(layout.buildDirectory.dir("release-validation/junit/tool-contract"))
        html.outputLocation.set(layout.buildDirectory.dir("release-validation/html/tool-contract"))
    }
}

val agentWorkflowTest by tasks.registering(Test::class) {
    description = "Runs headless agent workflow integration tests."
    group = "verification"

    testClassesDirs = sourceSets["test"].output.classesDirs
    classpath = sourceSets["test"].runtimeClasspath

    include("**/AgentWorkflowTest*")

    reports {
        junitXml.outputLocation.set(layout.buildDirectory.dir("release-validation/junit/agent-workflow"))
        html.outputLocation.set(layout.buildDirectory.dir("release-validation/html/agent-workflow"))
    }
}

val releaseValidationReport by tasks.registering {
    description = "Aggregates release validation results into build/release-validation/results.{json,md}."
    group = "verification"
    dependsOn(toolContractTest, agentWorkflowTest)

    doLast {
        val reportDir = layout.buildDirectory.dir("release-validation").get().asFile
        reportDir.mkdirs()

        // Collect JUnit XML results from both tasks and summarize them.
        val junitRoot = File(reportDir, "junit")
        val summary = StringBuilder()
        summary.appendLine("# Release Validation Summary")
        summary.appendLine()
        summary.appendLine("Generated: ${System.currentTimeMillis()}")
        summary.appendLine()
        summary.appendLine("| Task | Tests | Failures | Skipped |")
        summary.appendLine("|---|---|---|---|")

        val jsonTasks = StringBuilder()
        listOf("tool-contract", "agent-workflow").forEach { taskName ->
            val xmlDir = File(junitRoot, taskName)
            var tests = 0; var failures = 0; var skipped = 0
            xmlDir.walkTopDown().filter { it.extension == "xml" }.forEach { xml ->
                val content = xml.readText()
                tests    += Regex("""tests="(\d+)"""").find(content)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                failures += Regex("""failures="(\d+)"""").find(content)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                skipped  += Regex("""skipped="(\d+)"""").find(content)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            }
            val status = if (failures == 0) "PASS" else "FAIL"
            summary.appendLine("| $taskName | $tests | $failures | $skipped |")
            jsonTasks.appendLine("""    {"task":"$taskName","passed":${failures==0},"total":$tests,"failed":$failures,"skipped":$skipped},""")
        }

        val pluginVersion = project.version.toString()
        File(reportDir, "results.md").writeText(summary.toString())
        File(reportDir, "results.json").writeText(
            "{\n  \"pluginVersion\": \"$pluginVersion\",\n  \"timestamp\": \"${System.currentTimeMillis()}\",\n  \"tasks\": [\n${jsonTasks.toString().trimEnd().trimEnd(',')}\n  ]\n}\n"
        )
        logger.lifecycle("Release validation report written to ${reportDir.absolutePath}")
    }
}

val releaseCheck by tasks.registering {
    description = "Full pre-Marketplace release gate: tool contracts, agent workflows, and plugin verifier."
    group = "verification"
    // The agent loop and its golden transcripts are tested in the Llamatik-Coding-Agent repo, which publishes them.
    dependsOn(toolContractTest, agentWorkflowTest, releaseValidationReport)

    val includeModelSmoke = providers.gradleProperty("includeModelSmoke").orNull == "true"
    if (includeModelSmoke) {
        // Placeholder: model smoke task would be added here when implemented.
        logger.lifecycle("Model smoke tests not yet implemented; skipping.")
    }

    // Wire plugin verifier if it's available (IntelliJ Platform plugin 2.x exposes it).
    val verifierTaskName = "verifyPlugin"
    if (tasks.names.contains(verifierTaskName)) {
        dependsOn(verifierTaskName)
    }

    doLast {
        logger.lifecycle("releaseCheck completed. See build/release-validation/ for the full report.")
    }
}

// ── Debug config generation ───────────────────────────────────────────────────
// Pass -PforceLicensed=true on the Gradle command line (or in a run config) to
// enable Pro features locally. The generated file must have FORCE_LICENSED=false
// before building a release JAR.
val forceLicensed = providers.gradleProperty("forceLicensed").orNull == "true"
val generateDebugConfig by tasks.registering {
    val outFile = layout.projectDirectory.file("src/main/kotlin/com/llamatik/teammate/licensing/DebugConfig.kt")
    val licensed = forceLicensed
    inputs.property("forceLicensed", licensed)
    outputs.file(outFile)
    doLast {
        outFile.asFile.writeText("""package com.llamatik.teammate.licensing

internal object DebugConfig {
    const val FORCE_LICENSED: Boolean = $licensed
}
""")
    }
}
tasks.named("compileKotlin") { dependsOn(generateDebugConfig) }

// ── ProGuard obfuscation ──────────────────────────────────────────────────────

val proguardJar = layout.buildDirectory.file("libs/${rootProject.name}-${version}-obfuscated.jar")

// Stable symbol mapping kept across releases.  Committing this file means that
// obfuscated names stay consistent between versions, so stack traces from older
// releases can still be decoded with the matching mapping file.
// See: https://plugins.jetbrains.com/docs/marketplace/obfuscate-the-plugin.html
val proguardMappingFile = rootProject.file("proguard-mapping.txt")

val obfuscate by tasks.registering(ProGuardTask::class) {
    dependsOn(tasks.named("composedJar"))

    // Input: the assembled plugin JAR
    injars(tasks.named("composedJar").flatMap { task ->
        (task as AbstractArchiveTask).archiveFile
    })

    // Output: obfuscated JAR
    outjars(proguardJar)

    // Library JARs from runtime classpath (IntelliJ platform + dependencies)
    libraryjars(provider {
        configurations.runtimeClasspath.get().resolvedConfiguration.resolvedArtifacts
            .map { it.file }
            .filter { it.extension == "jar" }
    })

    // JDK libs: jrt-fs.jar plus the java.desktop jmod (contains javax.swing, java.awt)
    // needed so ProGuard can resolve method signatures in keepclassmembers rules.
    libraryjars(provider {
        fileTree("${System.getProperty("java.home")}/lib") { include("*.jar") }.files
    })

    configuration(file("proguard-rules.pro"))
    allowaccessmodification()

    // Write the mapping file so obfuscated names can be decoded in crash reports.
    // On subsequent builds, re-apply the existing mapping to keep names stable
    // across releases (JetBrains Marketplace recommendation).
    printmapping(proguardMappingFile)
    if (proguardMappingFile.exists()) {
        applymapping(proguardMappingFile)
    }

    verbose()
}

// Recompute StackMapTable attributes that ProGuard's -dontpreverify strips.
// Java 21 class files (major version 65) require StackMapTable for any method
// containing branch instructions; without it MethodHandles.Lookup.findConstructor
// throws a VerifyError that IntelliJ's findConstructorOrNull silently swallows,
// producing "Cannot find suitable constructor".
val recomputedJar = layout.buildDirectory.file("libs/${rootProject.name}-${version}-frames.jar")

val recomputeFrames by tasks.registering {
    dependsOn(obfuscate)
    inputs.file(proguardJar)
    outputs.file(recomputedJar)
    // The anonymous ClassWriter subclass is compiled as a Kotlin script inner class,
    // which holds an implicit reference to the Gradle script object.  That reference
    // cannot be serialised by the configuration cache, so we opt this task out.
    notCompatibleWithConfigurationCache("Uses a script-inner ClassWriter that captures Gradle script state")

    doLast {
        val inFile  = proguardJar.get().asFile
        val outFile = recomputedJar.get().asFile
        if (!inFile.exists()) return@doLast

        // Pre-load all class bytes from the JAR so we can resolve superclass names
        // without attempting to load IntelliJ/JDK classes from the Gradle classloader.
        val allClassBytes = mutableMapOf<String, ByteArray>()
        ZipFile(inFile).use { zf ->
            zf.entries().asSequence()
                .filter { it.name.endsWith(".class") }
                .forEach { e -> allClassBytes[e.name.removeSuffix(".class")] = zf.getInputStream(e).readBytes() }
        }

        ZipFile(inFile).use { zin ->
            ZipOutputStream(outFile.outputStream().buffered()).use { zout ->
                zin.entries().asSequence().forEach { entry ->
                    zout.putNextEntry(ZipEntry(entry.name))
                    val bytes = zin.getInputStream(entry).readBytes()
                    if (entry.name.endsWith(".class")) {
                        try {
                            val cr = ClassReader(bytes)
                            // SafeClassWriter overrides getCommonSuperClass to avoid
                            // loading platform classes that are absent from the Gradle classloader.
                            val cw = object : ClassWriter(ClassWriter.COMPUTE_FRAMES) {
                                override fun getCommonSuperClass(type1: String, type2: String): String {
                                    // Walk up the superclass chain for type1 until we find an
                                    // ancestor that is also an ancestor of type2.  For types we
                                    // don't have bytes for (platform / JDK classes) fall back to
                                    // "java/lang/Object", which is always safe.
                                    fun ancestors(name: String): List<String> {
                                        val result = mutableListOf<String>()
                                        var current: String? = name
                                        while (current != null && current != "java/lang/Object") {
                                            result += current
                                            val b = allClassBytes[current] ?: break
                                            current = try { ClassReader(b).superName } catch (_: Exception) { break }
                                        }
                                        result += "java/lang/Object"
                                        return result
                                    }
                                    val ancestors2 = ancestors(type2).toSet()
                                    return ancestors(type1).firstOrNull { it in ancestors2 } ?: "java/lang/Object"
                                }
                            }
                            // ClassReader.SKIP_FRAMES (= 4): discard existing (absent) frame info,
                            // let ClassWriter.COMPUTE_FRAMES regenerate StackMapTable from scratch.
                            cr.accept(cw, ClassReader.SKIP_FRAMES)
                            zout.write(cw.toByteArray())
                        } catch (e: Exception) {
                            logger.warn("recomputeFrames: skipped ${entry.name}: ${e.message}")
                            zout.write(bytes)
                        }
                    } else {
                        zout.write(bytes)
                    }
                    zout.closeEntry()
                }
            }
        }
        logger.lifecycle("StackMapTable frames recomputed → ${outFile.name}")
    }
}

// Obfuscation only runs for buildPlugin (distribution), NOT for runIde (development).
// After Gradle assembles the zip, we rewrite it in-place: replace the unobfuscated
// composedJar inside the archive with the ProGuard output.  This avoids fighting
// Gradle's build cache (mutating composedJar's declared output breaks cache correctness).
// Resolve composedJar archive name at configuration time (outside doLast) so no
// Gradle script object reference is captured, satisfying the configuration cache.
val composedJarArchiveName = tasks.named("composedJar", AbstractArchiveTask::class)
    .flatMap { it.archiveFileName }

tasks.named("buildPlugin") {
    dependsOn(recomputeFrames)
    // Wire the composedJar archive name as an input so it is recorded in the cache entry.
    val composedJarNameProvider = composedJarArchiveName
    val obfuscatedJarProvider = recomputedJar

    doLast {
        val obfuscatedFile = obfuscatedJarProvider.get().asFile
        if (!obfuscatedFile.exists()) return@doLast

        val zipTask = this as Zip
        val zipFile = zipTask.archiveFile.get().asFile
        if (!zipFile.exists()) return@doLast

        val composedJarName = composedJarNameProvider.get()
        val entryName = "LlamatikCode/lib/$composedJarName"

        // Rewrite the zip in-place: replace the unobfuscated composedJar entry with the
        // ProGuard output. Uses python3 (always available on macOS) to avoid JDK zip API
        // classloader issues inside the Gradle Kotlin DSL doLast action.
        val pyScript = """
import zipfile, os, sys
src = sys.argv[1]; entry = sys.argv[2]; replacement = sys.argv[3]
tmp = src + '.obftmp'
with zipfile.ZipFile(src, 'r') as zin, zipfile.ZipFile(tmp, 'w', zipfile.ZIP_DEFLATED) as zout:
    for item in zin.infolist():
        if item.filename == entry:
            zout.write(replacement, item.filename)
        else:
            zout.writestr(item, zin.read(item.filename))
os.replace(tmp, src)
print('Replaced', entry, 'with obfuscated jar')
""".trimIndent()
        val proc = ProcessBuilder("python3", "-c", pyScript, zipFile.absolutePath, entryName, obfuscatedFile.absolutePath)
            .redirectErrorStream(true)
            .start()
        val output = proc.inputStream.bufferedReader().readText()
        val exitCode = proc.waitFor()
        if (exitCode != 0) error("python3 zip rewrite failed (exit $exitCode):\n$output")
        logger.lifecycle("Obfuscated jar injected into ${zipFile.name}")
    }
}
