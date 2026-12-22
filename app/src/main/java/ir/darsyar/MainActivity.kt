package ir.darsyar

import android.media.*
import android.os.*
import android.widget.Toast
import androidx.activity.*
import androidx.activity.compose.setContent
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import ir.darsyar.*
import ir.darsyar.data.*
import ir.darsyar.domain.*
import ir.darsyar.ui.*
import kotlinx.coroutines.*

class MainActivity : ComponentActivity() {
    private val vm: StudyVM by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by vm.state.collectAsStateWithLifecycle()
            val nav = rememberNavController()
            val screen by nav.currentBackStackEntryAsState()
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            var party by remember { mutableIntStateOf(0) }
            val route = screen?.destination?.route
            LaunchedEffect(Unit) {
                while (isActive) {
                    now = System.currentTimeMillis()
                    if (state.options.until in 1..now) vm.finish()
                    delay(1000)
                }
            }
            LaunchedEffect(Unit) {
                vm.toast.collect { (text, win) ->
                    Toast.makeText(this@MainActivity, text, Toast.LENGTH_SHORT).show()
                    if (win) {
                        party++
                        if (state.options.vibration)
                            runCatching {
                                getSystemService(Vibrator::class.java)
                                    .vibrate(VibrationEffect.createOneShot(45, 70))
                            }
                        if (state.options.sound)
                            launch {
                                runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 38) }
                                    .getOrNull()
                                    ?.let {
                                        try {
                                            it.startTone(ToneGenerator.TONE_PROP_ACK, 200)
                                            delay(300)
                                        } finally {
                                            it.release()
                                        }
                                    }
                            }
                    }
                }
            }
            val jump: (String) -> Unit = { dest ->
                nav.navigate(dest) {
                    if (!dest.startsWith("book/")) popUpTo("home")
                    launchSingleTop = true
                }
            }
            val type =
                TextStyle(fontFamily = font, fontSize = 15.sp, color = Ink, lineHeight = 25.sp)
            MaterialTheme(
                colorScheme =
                    lightColorScheme(
                        primary = Teal,
                        onPrimary = Color.White,
                        background = Sky,
                        onBackground = Ink,
                        surface = Color.White,
                        onSurface = Ink,
                        onSurfaceVariant = Muted,
                        secondary = Teal,
                        primaryContainer = Mint,
                        surfaceVariant = Sky,
                        secondaryContainer = Mint,
                    ),
                typography =
                    Typography(
                        bodyLarge = type,
                        bodyMedium = type,
                        bodySmall = type,
                        labelLarge = type.copy(fontWeight = FontWeight.Bold),
                        titleLarge = type.copy(fontWeight = FontWeight.Bold, fontSize = 21.sp),
                    ),
            ) {
                CompositionLocalProvider(
                    LocalLayoutDirection provides LayoutDirection.Rtl,
                    library provides state,
                    model provides vm,
                    clock provides now,
                    go provides jump,
                    LocalTextStyle provides type,
                ) {
                    Box(
                        Modifier.fillMaxSize()
                            .background(
                                Brush.verticalGradient(listOf(Color(0xffe6f8ff), Color(0xfff9fdff)))
                            )
                            .safeDrawingPadding()
                    ) {
                        Drifters()
                        if (!state.loaded) {
                            CircularProgressIndicator(Modifier.align(Alignment.Center))
                        } else if (state.options.profile == null) {
                            Registration()
                        } else {
                            NavHost(
                                nav,
                                startDestination = "home",
                                modifier = Modifier.fillMaxSize(),
                                enterTransition = { fadeIn() + scaleIn(initialScale = .96f) },
                                exitTransition = { fadeOut() },
                            ) {
                                composable("home") { Home() }
                                composable("books") { Shelf() }
                                composable("review") { Review() }
                                composable("pending") { Review(1) }
                                composable("answered") { Review(4) }
                                composable("stats") { Stats() }
                                composable("settings") { Settings() }
                                composable("book/{id}") { entry ->
                                    val id = entry.arguments?.getString("id")?.toLongOrNull()
                                    state.books
                                        .firstOrNull { it.id == id }
                                        ?.let { Details(it) { nav.popBackStack() } }
                                }
                            }
                            val tabs =
                                listOf(
                                    "home" to "خانه",
                                    "books" to "کتاب‌ها",
                                    "review" to "مرور",
                                    "stats" to "آمار",
                                    "settings" to "تنظیمات",
                                )
                            val icons =
                                listOf(
                                    R.drawable.nav_home,
                                    R.drawable.nav_books,
                                    R.drawable.nav_review,
                                    R.drawable.nav_stats,
                                    R.drawable.nav_settings,
                                )
                            Row(
                                Modifier.align(Alignment.BottomCenter)
                                    .padding(horizontal = 7.dp, vertical = 8.dp)
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                                    .shadow(10.dp, RoundedCornerShape(26.dp))
                                    .background(Color.White.copy(.96f), RoundedCornerShape(26.dp))
                                    .border(1.dp, Color(0xffc5e8f7), RoundedCornerShape(26.dp))
                                    .selectableGroup()
                                    .padding(4.dp)
                            ) {
                                tabs.forEachIndexed { i, (dest, name) ->
                                    val active =
                                        route == dest ||
                                            (i == 1 && route?.startsWith("book/") == true) ||
                                            (i == 2 && route in listOf("pending", "answered"))
                                    Column(
                                        Modifier.weight(1f)
                                            .clip(RoundedCornerShape(21.dp))
                                            .background(if (active) Mint else Color.Transparent)
                                            .selectable(selected = active, role = Role.Tab) {
                                                jump(dest)
                                            }
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Art(
                                            icons[i],
                                            if (active) 43 else 39,
                                            Modifier.height(44.dp),
                                        )
                                        Text(
                                            name,
                                            fontSize = 13.sp,
                                            lineHeight = 21.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (active) Color(0xff006857) else Ink,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                        if (party > 0) key(party) { Confetti() }
                    }
                }
            }
        }
    }
}

@Composable
private fun Drifters() {
    val t = rememberInfiniteTransition(label = "sky")
    val phase by
        t.animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
            label = "float",
        )
    BoxWithConstraints(Modifier.fillMaxSize()) {
        listOf(
                R.drawable.star,
                R.drawable.pencil,
                R.drawable.books,
                R.drawable.rocket,
                R.drawable.cloud,
                R.drawable.star,
            )
            .forEachIndexed { i, id ->
                Art(
                    id,
                    if (i == 4) 68 else 42,
                    Modifier.offset(
                            if (i % 2 == 0) 0.dp else maxWidth - 42.dp,
                            maxHeight * (.07f + .155f * i),
                        )
                        .graphicsLayer {
                            alpha = .32f
                            translationY = (phase - .5f) * (if (i % 2 == 0) 60 else -60)
                            rotationZ = phase * 14 - 7
                        },
                )
            }
    }
}

@Composable
private fun Confetti() {
    val amount = remember { Animatable(0f) }
    LaunchedEffect(Unit) { amount.animateTo(1f, tween(1700, easing = LinearEasing)) }
    val colors = listOf(Teal, Color(0xffffb12d), Color(0xffff7466), Color(0xff48abed))
    Canvas(Modifier.fillMaxSize()) {
        repeat(64) { i ->
            val v = amount.value
            val point =
                Offset(
                    size.width * ((i * 37 % 101) / 100f) + 60 * kotlin.math.sin(v * 10 + i),
                    size.height * (1.55f * v * v - i % 8 * .05f),
                )
            drawRoundRect(
                colors[i % 4],
                point,
                Size(7.dp.toPx(), 10.dp.toPx()),
                CornerRadius(4f),
                alpha = 1 - v * v,
            )
        }
    }
}
