package com.limao.unzip

import android.content.Intent
import android.app.LocaleManager
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.limao.unzip.engine.api.AbortPoint
import com.limao.unzip.engine.api.ExtractResult
import com.limao.unzip.engine.api.ProgressSnapshot
import com.limao.unzip.engine.api.ProgressState
import com.limao.unzip.files.FileListActivity
import com.limao.unzip.files.ProgressActivity
import com.limao.unzip.webdav.WebDavActivity
import java.io.File
import java.net.ServerSocket
import java.util.UUID
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class M3EUiTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var fixtureDir: File
    private var previousResult: ExtractResult? = null
    private var previousProgress: ProgressSnapshot? = null
    private var previousGridLayout = false
    private var previousLocales = LocaleListCompat.getEmptyLocaleList()
    private var previousWebDavValues = emptyMap<String, String?>()

    @Before
    fun setup() {
        fixtureDir = File(context.cacheDir, "m3e-ui-${UUID.randomUUID()}")
        check(fixtureDir.mkdirs())
        File(fixtureDir, "note.txt").writeText("Polaris UI fixture")
        File(fixtureDir, "other.txt").writeText("Another fixture")
        ObjectGraph.init(context)
        previousGridLayout = isGridLayout()
        previousLocales = if (Build.VERSION.SDK_INT >= 33) {
            LocaleListCompat.wrap(context.getSystemService(LocaleManager::class.java).applicationLocales)
        } else {
            AppCompatDelegate.getApplicationLocales()
        }
        val webDavPrefs = context.getSharedPreferences("webdav", 0)
        previousWebDavValues = listOf("url", "user", "pass").associateWith { webDavPrefs.getString(it, null) }
        previousResult = ObjectGraph.activeResult.value
        previousProgress = ObjectGraph.activeProgress.value
        ObjectGraph.activeResult.value = null
        ObjectGraph.activeProgress.value = null
    }

    @After
    fun cleanup() {
        ObjectGraph.activeResult.value = previousResult
        ObjectGraph.activeProgress.value = previousProgress
        context.getSharedPreferences("ui", 0).edit().putBoolean("dual", previousGridLayout).apply()
        context.getSharedPreferences("webdav", 0).edit().apply {
            previousWebDavValues.forEach { (key, value) -> putString(key, value) }
        }.apply()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppCompatDelegate.setApplicationLocales(previousLocales)
        }
        check(fixtureDir.canonicalFile.parentFile == context.cacheDir.canonicalFile)
        fixtureDir.deleteRecursively()
    }

    @Test
    fun emptyWebDavDirectoryShowsEmptyStateWithoutConnectionError() {
        ServerSocket(0).use { server ->
            server.soTimeout = 5_000
            val responseBody = "<d:multistatus xmlns:d=\"DAV:\"/>".toByteArray()
            val responseThread = Thread {
                server.accept().use { socket ->
                    val input = socket.getInputStream().bufferedReader()
                    var bodyLength = 0
                    while (true) {
                        val header = input.readLine() ?: break
                        if (header.isEmpty()) break
                        if (header.startsWith("Content-Length:", ignoreCase = true)) {
                            bodyLength = header.substringAfter(':').trim().toInt()
                        }
                    }
                    repeat(bodyLength) { input.read() }
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 207 Multi-Status\r\nContent-Length: ${responseBody.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(responseBody)
                        flush()
                    }
                }
            }.apply { isDaemon = true; start() }
            context.getSharedPreferences("webdav", 0).edit()
                .putString("url", "http://127.0.0.1:${server.localPort}/dav/")
                .putString("user", "").putString("pass", "").apply()
            ActivityScenario.launch<WebDavActivity>(Intent(context, WebDavActivity::class.java)).use {
                waitForText(context.getString(R.string.list_none))
                compose.onNodeWithText(context.getString(R.string.webdav_list_error)).assertDoesNotExist()
                compose.onNodeWithText(context.getString(R.string.preparing)).assertDoesNotExist()
            }
            responseThread.join(1_000)
        }
    }

    @Test
    fun languageSelectionMatchesResourcesAndCanSwitchFromSystemDefault() {
        InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(
            "appops set com.limao.unzip MANAGE_EXTERNAL_STORAGE allow",
        ).close()
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use { scenario ->
            var settingsLabel = ""
            var english = false
            scenario.onActivity {
                settingsLabel = it.getString(R.string.tab_mine)
                english = it.resources.configuration.locales[0].language == "en"
            }
            compose.onNodeWithText(settingsLabel).performClick()
            val currentLabel = if (english) "English" else "中文"
            compose.onNodeWithText(currentLabel).assertIsOn()
            val targetLabel = if (english) "中文" else "English"
            compose.onNodeWithText(targetLabel).performClick()
            waitForText(if (english) "设置" else "Settings")
            compose.onNodeWithText(targetLabel).assertIsOn()
        }
    }

    @Test
    fun searchAndSelectionSurviveRecreationAndLayoutSwitch() {
        ActivityScenario.launch<FileListActivity>(browserIntent()).use { scenario ->
            waitForText("note.txt")
            compose.onNodeWithContentDescription(context.getString(R.string.search_hint)).performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement("note")
            compose.onNodeWithText("note.txt").performTouchInput { longClick() }
            val selectedTitle = context.getString(R.string.sel_title, 1)
            waitForText(selectedTitle)
            scenario.recreate()
            waitForText(selectedTitle)
            compose.onAllNodesWithText(selectedTitle).onFirst().assertIsDisplayed()
            compose.onNodeWithContentDescription(context.getString(R.string.sel_exit)).performClick()
            compose.onNode(hasSetTextAction()).assertIsDisplayed()
            compose.onNodeWithText("note.txt").assertIsDisplayed()
            compose.onNodeWithContentDescription(
                context.getString(if (isGridLayout()) R.string.view_list else R.string.view_grid),
            ).performClick()
            compose.onNodeWithText("note.txt").assertIsDisplayed()
            compose.onNodeWithText("other.txt").assertDoesNotExist()
        }
    }

    @Test
    fun browserWithoutPathUsesStorageRoot() {
        val intent = Intent(context, FileListActivity::class.java)
            .putExtra(FileListActivity.EXTRA_MODE, "browser")
        ActivityScenario.launch<FileListActivity>(intent).use {
            compose.onNodeWithContentDescription(context.getString(R.string.archive_format)).assertIsDisplayed()
        }
    }

    @Test
    fun formatPickerChangesPrimaryActionWithoutStartingCompression() {
        ActivityScenario.launch<FileListActivity>(browserIntent()).use {
            waitForText("note.txt")
            compose.onNodeWithContentDescription(context.getString(R.string.archive_format)).performClick()
            val sevenZip = context.getString(R.string.compress_7z)
            compose.onNodeWithText(sevenZip).performClick()
            compose.onNodeWithText(sevenZip).assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.compress_zip)).assertDoesNotExist()
        }
    }

    @Test
    fun newFileDialogRejectsPathTraversal() {
        ActivityScenario.launch<FileListActivity>(browserIntent()).use {
            waitForText("note.txt")
            compose.onNodeWithContentDescription(context.getString(R.string.new_folder)).performClick()
            compose.onNodeWithText(context.getString(R.string.new_file)).performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement("../escape.txt")
            compose.onNodeWithText("OK").assertIsNotEnabled()
        }
    }

    @Test
    fun completedProgressSurvivesRecreationAndStaleRunningSnapshot() {
        ObjectGraph.activeProgress.value = ProgressSnapshot(
            ProgressState.RUNNING, 10, 100, 10, 100, 1, 2, "note.txt",
        )
        ObjectGraph.activeResult.value = ExtractResult.Completed(2, 100, 5, emptyList(), 0, 2, 100)
        ActivityScenario.launch<ProgressActivity>(Intent(context, ProgressActivity::class.java)).use { scenario ->
            val doneTitle = context.getString(R.string.progress_done)
            waitForText(doneTitle)
            compose.onNodeWithText("100%").assertIsDisplayed()
            scenario.recreate()
            waitForText(doneTitle)
            compose.onNodeWithText("100%").assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.progress_cancel)).assertDoesNotExist()
        }
    }

    @Test
    fun abortedProgressOffersCloseInsteadOfRunningForever() {
        ObjectGraph.activeResult.value = ExtractResult.Aborted(0, 0, AbortPoint(0, null, 0))
        ActivityScenario.launch<ProgressActivity>(Intent(context, ProgressActivity::class.java)).use {
            waitForText(context.getString(R.string.progress_aborted))
            compose.onNodeWithText(context.getString(R.string.progress_close)).assertIsDisplayed()
            compose.onNodeWithText(context.getString(R.string.progress_cancel)).assertDoesNotExist()
        }
    }

    private fun browserIntent() = Intent(context, FileListActivity::class.java)
        .putExtra(FileListActivity.EXTRA_MODE, "browser")
        .putExtra(FileListActivity.EXTRA_PATH, fixtureDir.absolutePath)

    private fun isGridLayout() = context.getSharedPreferences("ui", 0).getBoolean("dual", false)

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }
}
