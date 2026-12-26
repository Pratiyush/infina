package dev.infina

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import android.speech.RecognizerIntent
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The optional home screen. It never starts or waits for Linux, so a broken Linux cannot take the
 * phone's home screen with it.
 */
class HomeActivity : ComponentActivity() {
    val app get() = application as InfinaApp
    var query by mutableStateOf("")
    var drawer by mutableStateOf(false)
    /** Raised each time the user returns home, to refresh what may have changed. */
    var visits by mutableIntStateOf(0)
        private set
    /** Raised by the Home button, to go back to the first page. */
    var homePresses by mutableIntStateOf(0)
        private set
    internal val focus = FocusRequester()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shownLocales = resources.configuration.locales
        setContent {
            LaunchedEffect(Palette.theme.isLight, app.wallpaper.choice) {
                styleBars()
                // Android draws its own wallpaper behind a window that asks for it and is see-through.
                val system = app.wallpaper.choice == "system"
                window.setBackgroundDrawable(ColorDrawable(if (system) android.graphics.Color.TRANSPARENT else 0xFF000000.toInt() or Palette.theme.background))
                if (system) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            }
            CompositionLocalProvider(LocalMotion provides (visits >= 0 && ValueAnimator.areAnimatorsEnabled())) { HomeScreen(this) }
        }
    }

    /** Android hands over a new language before the text in it is ready, so start the screen afresh. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.locales != shownLocales) { shownLocales = newConfig.locales; window.decorView.post { recreate() } }
    }
    private var shownLocales: LocaleList? = null

    override fun onStart() { super.onStart(); app.alerts.homeVisible = true; app.reminders.check(); visits++ }
    override fun onStop() { app.alerts.homeVisible = false; app.voice.close(); super.onStop() }
    /** The Home button while already home. */
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); closeDrawer(); visits++; homePresses++ }

    fun closeDrawer() { query = ""; drawer = false }

    /** Opens the terminal screen, then does something there once Linux is ready. */
    fun inTerminal(action: ((MainActivity) -> Unit)? = null) {
        closeDrawer()
        app.ui.panel = null
        app.ui.pending = action
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private val speech = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { said ->
            query = said
            drawer = true
            // Spoken requests run at once, without a second tap.
            val done = if (parseReminder(said, System.currentTimeMillis()) == null) parsePhone(said)?.run(app, this) else null
            if (done != null) { app.pet.hear(done); closeDrawer() }
        }
    }
    /** Android's own dictation, which asks for the microphone itself. */
    fun listen(): Boolean = try {
        speech.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)); true
    } catch (e: ActivityNotFoundException) { false }

    /** With a physical keyboard, typing on the home screen starts a search. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val c = event.unicodeChar
        if (c > 32 && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed) {
            query += String(Character.toChars(c)); drawer = true
            runCatching { focus.requestFocus() }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeScreen(activity: HomeActivity) {
    val app = activity.app
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var changes by remember { mutableIntStateOf(0) }
    val focus = LocalFocusManager.current
    val tabs = app.sessions.tabs
    // The agent deck, home, then every open terminal, live.
    val pager = rememberPagerState(1) { 2 + tabs.size }
    val scope = rememberCoroutineScope()
    val typing = WindowInsets.isImeVisible && !activity.drawer

    DisposableEffect(Unit) { val stop = app.launcher.watch { changes++ }; onDispose { stop() } }
    LaunchedEffect(changes) { apps = withContext(Dispatchers.IO) { app.launcher.load().also(app.launcher::fillDock) }; app.launcher.refreshDock() }
    LaunchedEffect(activity.visits) { focus.clearFocus() } // coming home should not open the keyboard
    LaunchedEffect(activity.visits, tabs.size) {
        while (true) {
            app.running = if (app.tmux.isRunning) withContext(Dispatchers.IO) { parseRunning(app.linux.run("infina", "running", "--tsv").orEmpty()) } else emptyList()
            delay(15_000)
        }
    }
    LaunchedEffect(activity.homePresses) { if (activity.homePresses > 0) pager.animateScrollToPage(1) }
    LaunchedEffect(pager.settledPage) { tabs.getOrNull(pager.settledPage - 2)?.let(app.sessions::select) }
    LaunchedEffect(activity.drawer) { if (!activity.drawer) focus.clearFocus() }
    // Home is the bottom of the stack: Back only closes things.
    BackHandler { if (activity.drawer) activity.closeDrawer() else { focus.clearFocus(); scope.launch { pager.animateScrollToPage(1) } } }

    Box(Modifier.fillMaxSize()) {
        Backdrop(app)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 8.dp).padding(bottom = 6.dp), Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val strip = if (app.pet.enabled && !typing) 66.dp else 0.dp
                // Off the screen while the app list is open, so it does not show through.
                if (!activity.drawer) HorizontalPager(pager, Modifier.fillMaxSize().padding(bottom = strip), pageSpacing = 12.dp) { page ->
                    when (page) {
                        0 -> DeckPage(activity)
                        1 -> FrontPage(activity) { scope.launch { pager.animateScrollToPage(0) } }
                        else -> tabs.getOrNull(page - 2)?.let { LiveTerminal(activity, it, Modifier.fillMaxSize()) }
                    }
                }
                if (!typing && !activity.drawer) PetCorner(activity, Modifier.align(Alignment.BottomEnd))
                if (activity.drawer) Drawer(activity, apps)
            }
            if (typing) HomeKeys(app)
            else {
                if (!activity.drawer) {
                    if (pager.pageCount > 2) Dots(pager.pageCount, pager.currentPage)
                    Dock(activity, apps)
                }
                AskBar(activity, apps)
            }
        }
    }
}

@Composable
private fun Backdrop(app: InfinaApp) {
    val picture by produceState<ImageBitmap?>(null, app.wallpaper.choice, app.wallpaper.version, Palette.theme.id) {
        value = withContext(Dispatchers.IO) { app.wallpaper.load(Palette.theme.id)?.asImageBitmap() }
    }
    if (app.wallpaper.choice != "system") Box(Modifier.fillMaxSize().background(Palette.background))
    picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
}

@Composable
private fun Dots(count: Int, current: Int) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
    for (i in 0 until count) Box(Modifier.size(if (i == current) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (i == current) Palette.accent else Color.White.copy(alpha = 0.6f)))
}

/** Read straight from disk, without starting Linux. */
internal fun InfinaApp.projectFolders() = File(filesDir, "home/projects").listFiles { f -> f.isDirectory }.orEmpty()
    .sortedByDescending { it.lastModified() }.map { it.name }.filter { !it.startsWith(".") }.take(20)
