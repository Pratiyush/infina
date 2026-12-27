package dev.infina

import android.animation.ValueAnimator
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import android.provider.ContactsContract.CommonDataKinds.Phone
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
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
    /** The text in the bar was just spoken, and is waiting to be acted on. */
    var spoken by mutableStateOf(false)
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
            LaunchedEffect(Palette.theme.background, app.wallpaper.choice) {
                // Android draws its own wallpaper behind a window that asks for it and is see-through.
                val system = app.wallpaper.choice == "system"
                window.setBackgroundDrawable(ColorDrawable(if (system) android.graphics.Color.TRANSPARENT else 0xFF000000.toInt() or Palette.theme.background))
                if (system) window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) else window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            }
            CompositionLocalProvider(LocalMotion provides (visits >= 0 && ValueAnimator.areAnimatorsEnabled())) { HomeScreen(this) }
            AskDialog(app)
            StartDialog(app) { s, folder -> inTerminal { it.app.sessions.openAgent(folder, *agentOptions(s)) } }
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
            spoken = true
        }
    }
    private var waiting: Reach? = null
    private val askPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { got ->
        val r = waiting; waiting = null
        if (r != null) if (app.reacher.missing(r).isEmpty()) reach(r) else app.pet.hear(getString(R.string.reach_permission))
    }
    /** Android's own contact picker. It hands over the one number that was tapped and nothing else. */
    private val pickPerson = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val r = waiting; waiting = null
        val number = result.data?.data?.let { uri -> runCatching { contentResolver.query(uri, arrayOf(Phone.NUMBER), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } }.getOrNull() }
        if (r != null && number != null) { app.reacher.people.remember(r.who, number); reach(r) }
    }
    /** Calls or asks someone the user named. Learns who that is and gets Android's permission the first time. */
    fun reach(r: Reach) {
        closeDrawer()
        val number = app.reacher.people.number(r.who)
        val missing = app.reacher.missing(r)
        val recent = if (r.question?.isEmpty() == true) app.reacher.recent(r.who) else null
        when {
            recent != null -> app.pet.hear(getString(R.string.reach_says, recent.who, recent.reply))
            number == null -> {
                waiting = r
                android.widget.Toast.makeText(this, getString(R.string.reach_who, r.who), android.widget.Toast.LENGTH_LONG).show()
                try { pickPerson.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI)) } catch (e: ActivityNotFoundException) { waiting = null; app.pet.hear(getString(R.string.reach_failed)) }
            }
            missing.isNotEmpty() -> { waiting = r; askPermissions.launch(missing.toTypedArray()) }
            else -> kotlin.concurrent.thread(name = "reach") { app.reacher.confirmAndDo(r, number)?.let { said -> runOnUiThread { app.pet.hear(said) } } }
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
        Backdrop(activity)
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
private fun Backdrop(activity: HomeActivity) {
    val app = activity.app
    val screen = LocalConfiguration.current
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(app.wallpaper.choice, app.wallpaper.version, Palette.theme.id, screen.orientation) {
        val (loaded, behind) = withContext(Dispatchers.IO) {
            val b = app.wallpaper.load(Palette.theme.id)
            b to app.wallpaper.behindBars(b, screen.screenWidthDp, screen.screenHeightDp)
        }
        picture = loaded?.asImageBitmap()
        activity.styleBars(behind?.first ?: Palette.theme.isLight, behind?.second ?: Palette.theme.isLight)
    }
    if (app.wallpaper.choice != "system") Box(Modifier.fillMaxSize().background(Palette.background))
    // Apps may not look at Android's wallpaper, so the theme's colour goes softly behind the clock and the buttons.
    // It also has to be erased first, or old frames stay where nothing is drawn.
    else Column(Modifier.fillMaxSize().drawBehind { drawRect(Color.Transparent, blendMode = BlendMode.Clear) }) {
        val tint = Palette.background.copy(alpha = 0.8f)
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to tint, 0.7f to tint, 1f to Color.Transparent)).statusBarsPadding().height(14.dp))
        Spacer(Modifier.weight(1f))
        Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, 0.3f to tint, 1f to tint)).navigationBarsPadding().height(14.dp))
    }
    picture?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
}

@Composable
private fun Dots(count: Int, current: Int) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
    for (i in 0 until count) Box(Modifier.size(if (i == current) 18.dp else 6.dp, 6.dp).clip(CircleShape).background(if (i == current) Palette.accent else Color.White.copy(alpha = 0.6f)))
}

/** Read straight from disk, without starting Linux. */
internal fun InfinaApp.projectFolders() = File(filesDir, "home/projects").listFiles { f -> f.isDirectory }.orEmpty()
    .sortedByDescending { it.lastModified() }.map { it.name }.filter { !it.startsWith(".") }.take(20)
