package com.shadow.launcher

import android.content.*
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { App() } }
    }
}

class AppInfo(val name: String, val pkg: String, val icon: ImageBitmap)

fun Context.apps(): List<AppInfo> = packageManager
    .queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    .map {
        val d = it.loadIcon(packageManager)
        val bmp = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 128, 128); d.draw(android.graphics.Canvas(bmp))
        AppInfo(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, bmp.asImageBitmap())
    }.sortedBy { it.name.lowercase() }

fun Context.go(i: Intent) { runCatching { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
fun Context.category(c: String) = go(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, c))

val verses = listOf(
    "I can do all things through Christ which strengtheneth me.\nPhilippians 4:13",
    "Be strong and of a good courage.\nJoshua 1:9",
    "Fear thou not; for I am with thee.\nIsaiah 41:10",
    "For I know the thoughts that I think toward you, saith the LORD.\nJeremiah 29:11",
    "The LORD is my shepherd; I shall not want.\nPsalm 23:1",
    "God is our refuge and strength, a very present help in trouble.\nPsalm 46:1",
    "Trust in the LORD with all thine heart.\nProverbs 3:5",
    "In all thy ways acknowledge him, and he shall direct thy paths.\nProverbs 3:6",
    "Strength and honour are her clothing.\nProverbs 31:25",
    "They that wait upon the LORD shall renew their strength.\nIsaiah 40:31",
    "All things work together for good to them that love God.\nRomans 8:28",
    "Be careful for nothing.\nPhilippians 4:6",
    "For God hath not given us the spirit of fear.\n2 Timothy 1:7",
    "Now faith is the substance of things hoped for.\nHebrews 11:1",
    "If any of you lack wisdom, let him ask of God.\nJames 1:5",
    "Casting all your care upon him; for he careth for you.\n1 Peter 5:7",
    "Come unto me, all ye that labour and are heavy laden.\nMatthew 11:28",
    "With God all things are possible.\nMatthew 19:26",
    "Be of good cheer; I have overcome the world.\nJohn 16:33",
    "Let us not be weary in well doing.\nGalatians 6:9",
    "He will not fail thee, neither forsake thee.\nDeuteronomy 31:8",
    "My help cometh from the LORD.\nPsalm 121:2",
    "I am fearfully and wonderfully made.\nPsalm 139:14",
    "They are new every morning: great is thy faithfulness.\nLamentations 3:23",
    "For we walk by faith, not by sight.\n2 Corinthians 5:7",
    "Hatred stirreth up strifes: but love covereth all sins.\nProverbs 10:12")

fun Context.picture(u: Uri): ImageBitmap? = runCatching {
    android.graphics.ImageDecoder.decodeBitmap(android.graphics.ImageDecoder.createSource(contentResolver, u)) { d, info, _ ->
        d.setTargetSampleSize(maxOf(1, info.size.height / 2000))
    }.asImageBitmap()
}.getOrNull()

@Suppress("DEPRECATION", "MissingPermission")
fun Context.myCity(): String? = runCatching {
    val m = getSystemService(Context.LOCATION_SERVICE) as android.location.LocationManager
    val l = m.getProviders(true).firstNotNullOfOrNull { m.getLastKnownLocation(it) }!!
    android.location.Geocoder(this).getFromLocation(l.latitude, l.longitude, 1)!!.first().locality
}.getOrNull()

fun tinted(c: Color) = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    .4f * c.red, .8f * c.red, .2f * c.red, 0f, 40f * c.red,
    .4f * c.green, .8f * c.green, .2f * c.green, 0f, 40f * c.green,
    .4f * c.blue, .8f * c.blue, .2f * c.blue, 0f, 40f * c.blue,
    0f, 0f, 0f, 1f, 0f)))

fun weather(city: String): String {
    val g = JSONObject(URL("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + URLEncoder.encode(city, "UTF-8")).readText())
        .getJSONArray("results").getJSONObject(0)
    val c = JSONObject(URL("https://api.open-meteo.com/v1/forecast?latitude=${g.getDouble("latitude")}&longitude=${g.getDouble("longitude")}&current=temperature_2m,apparent_temperature,relative_humidity_2m").readText())
        .getJSONObject("current")
    return "${g.getString("name")}  ${c.getDouble("temperature_2m")}°C\nFeels ${c.getDouble("apparent_temperature")}° · Humidity ${c.getInt("relative_humidity_2m")}%"
}

@Composable
fun App() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("s", 0) }
    var girl by remember { mutableStateOf(prefs.getBoolean("girl", false)) }
    var screen by remember { mutableStateOf("splash") }
    var now by remember { mutableStateOf(Date()) }
    var level by remember { mutableIntStateOf(0) }
    var temp by remember { mutableFloatStateOf(0f) }
    var volts by remember { mutableFloatStateOf(0f) }
    var plugged by remember { mutableStateOf(false) }
    var theme by remember { mutableIntStateOf(prefs.getInt("theme", 0)) }
    val accent = Color((if (girl) longArrayOf(0xFFFF4D8D, 0xFF8B2EFF, 0xFFE6D6FF, 0xFFC86BFF, 0xFFFF2E9A)
        else longArrayOf(0xFFFF1A1A, 0xFF9B4DFF, 0xFFDDDDDD, 0xFF2E8BFF, 0xFFE10600))[theme])
    var wall by remember { mutableStateOf(prefs.getString("wall", null)) }
    val picture = remember(wall) { wall?.let { ctx.picture(Uri.parse(it)) } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) {
            runCatching { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            wall = u.toString(); prefs.edit().putString("wall", wall).apply()
        }
    }

    LaunchedEffect(Unit) { delay(1800); if (screen == "splash") screen = "home" }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                level = i.getIntExtra("level", 0) * 100 / i.getIntExtra("scale", 100)
                temp = i.getIntExtra("temperature", 0) / 10f
                volts = i.getIntExtra("voltage", 0) / 1000f
                val p = i.getIntExtra("plugged", 0) != 0
                if (p && !plugged) screen = "charge"
                if (!p && screen == "charge") screen = "home"
                plugged = p
            }
        }
        ctx.registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { ctx.unregisterReceiver(r) }
    }
    BackHandler { screen = "home" }

    var drag by remember { mutableFloatStateOf(0f) }
    Box(Modifier.fillMaxSize().background(Color.Black).pointerInput(screen) {
        if (screen == "home") detectVerticalDragGestures(onDragStart = { drag = 0f }, onDragEnd = { if (drag < -120) screen = "drawer" }) { _, y -> drag += y }
    }) {
        if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop, alpha = .7f)
        else Scene(accent, girl, screen == "home", theme)
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp)) {
            when (screen) {
                "splash" -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                    Logo(accent, girl, 200.dp)
                    T("SHADOW", 48, bold = true); T("L A U N C H E R", 18)
                    T(if (girl) "SHADOW GIRL EDITION" else "SHADOW CLAN EDITION", 14, accent)
                }
                "home" -> {
                    var city by remember { mutableStateOf(prefs.getString("city", "Harare")!!) }
                    var sky by remember { mutableStateOf("Loading weather…") }
                    var edit by remember { mutableStateOf(false) }
                    LaunchedEffect(city) {
                        while (true) {
                            sky = withContext(Dispatchers.IO) { runCatching { weather(city) }.getOrNull() }
                                ?: prefs.getString("sky", "Weather offline · tap to set city")!!
                            prefs.edit().putString("sky", sky).apply()
                            delay(30 * 60_000L)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Logo(accent, girl, 56.dp)
                        TextButton({ girl = !girl; prefs.edit().putBoolean("girl", girl).apply() }) { T(if (girl) "Boy edition" else "Girl edition", 14, accent) }
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        TextButton({ theme = (theme + 1) % 5; prefs.edit().putInt("theme", theme).apply() }) {
                            T(listOf("Crow", "Rain", "Mask", "War", "Nitro")[theme] + " theme ›", 13, accent)
                        }
                        TextButton({ pick.launch(arrayOf("image/*")) }) { T("Photo", 13, accent) }
                        TextButton({ ctx.go(Intent(android.app.WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(android.app.WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(ctx, LiveWall::class.java))) }) { T("Live", 13, accent) }
                        if (wall != null) TextButton({ wall = null; prefs.edit().remove("wall").apply() }) { T("Reset", 13, accent) }
                    }
                    T(SimpleDateFormat("HH:mm", Locale.getDefault()).format(now), 72)
                    T(SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(now), 16, accent)
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.glass(accent).clickable { edit = true }.padding(12.dp)) { T(sky, 14) }
                    Spacer(Modifier.weight(1f))
                    var step by remember { mutableIntStateOf(0) }
                    Box(Modifier.clickable { step++ }) { T(verses[((LocalDate.now().toEpochDay() + step) % verses.size).toInt()], 14) }
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Btn("▣", "Gallery", accent) { ctx.category(Intent.CATEGORY_APP_GALLERY) }
                        Btn("♫", "Music", accent) { screen = "music" }
                        Btn("⌂", "Default", accent) { ctx.go(Intent(Settings.ACTION_HOME_SETTINGS)) }
                        Btn("⚙", "Settings", accent) { ctx.go(Intent(Settings.ACTION_SETTINGS)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().glass(accent).padding(10.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Btn("✆", "", accent) { ctx.go(Intent(Intent.ACTION_DIAL)) }
                        Btn("✉", "", accent) { ctx.category(Intent.CATEGORY_APP_MESSAGING) }
                        Box(Modifier.border(2.dp, accent, CircleShape).clickable { screen = "drawer" }.padding(8.dp)) { Logo(accent, girl, 56.dp) }
                        Btn("◎", "", accent) { ctx.go(Intent(Intent.ACTION_VIEW, Uri.parse("https://google.com"))) }
                        Btn("◉", "", accent) { ctx.go(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)) }
                    }
                    if (edit) {
                        var text by remember { mutableStateOf(city) }
                        val locate = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                            val found = if (ok) ctx.myCity() else null
                            if (found != null) { city = found; prefs.edit().putString("city", found).apply(); edit = false }
                            else android.widget.Toast.makeText(ctx, "Location not found, type your city", 1).show()
                        }
                        AlertDialog({ edit = false },
                            confirmButton = { TextButton({ city = text; prefs.edit().putString("city", text).apply(); edit = false }) { Text("Save") } },
                            title = { Text("Your city") }, text = { OutlinedTextField(text, { text = it }) },
                            dismissButton = { TextButton({ locate.launch(android.Manifest.permission.ACCESS_COARSE_LOCATION) }) { Text("Use GPS") } })
                    }
                }
                "drawer" -> {
                    var q by remember { mutableStateOf("") }
                    val all = remember { ctx.apps() }
                    Logo(accent, girl, 72.dp, Modifier.align(Alignment.CenterHorizontally))
                    TextButton({ ctx.go(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Turn on badges", color = accent) }
                    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search apps") }, singleLine = true)
                    LazyVerticalGrid(GridCells.Fixed(4), Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        items(all.filter { it.name.contains(q, true) }) { a ->
                            Column(Modifier.clickable { ctx.packageManager.getLaunchIntentForPackage(a.pkg)?.let { ctx.go(it) } }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    Image(a.icon, a.name, Modifier.size(60.dp).glass(accent).padding(9.dp), colorFilter = tinted(accent))
                                    val n = Badges.counts.value[a.pkg] ?: 0
                                    if (n > 0) Text(if (n > 99) "99+" else "$n", Modifier.align(Alignment.TopEnd).background(accent, CircleShape).padding(horizontal = 5.dp), color = Color.Black, fontSize = 11.sp)
                                }
                                Text(a.name, color = Color.White, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                }
                "music" -> MusicScreen(accent, girl)
                "charge" -> Column(Modifier.fillMaxSize().clickable { screen = "home" }, Arrangement.Center, Alignment.CenterHorizontally) {
                    val pulse by rememberInfiniteTransition(label = "p").animateFloat(0.9f, 1.1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "s")
                    Box(Modifier.size(260.dp).scale(pulse).border(5.dp, accent, CircleShape), Alignment.Center) { Logo(accent, girl, 190.dp) }
                    T("$level%", 72, bold = true); T("⚡ Charging", 20, accent)
                    LinearProgressIndicator({ level / 100f }, Modifier.fillMaxWidth().height(14.dp), color = accent)
                    Spacer(Modifier.height(24.dp))
                    T("Temp $temp°C   ·   Voltage ${"%.2f".format(volts)} V", 16)
                    T(verses[0], 14)
                }
            }
        }
    }
}

@Composable
fun T(s: String, size: Int, color: Color = Color.White, bold: Boolean = false) =
    Text(s, color = color, fontSize = size.sp, lineHeight = (size * 1.3f).sp, fontWeight = if (bold) FontWeight.Black else FontWeight.Normal, textAlign = TextAlign.Center)

fun Modifier.glass(c: Color) = clip(RoundedCornerShape(24.dp)).background(Color(0x99150810)).border(1.dp, c, RoundedCornerShape(24.dp))

@Composable
fun Btn(symbol: String, label: String, c: Color, click: () -> Unit) = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Box(Modifier.size(52.dp).glass(c).clickable(onClick = click), Alignment.Center) { T(symbol, 24) }
    if (label.isNotEmpty()) T(label, 11)
}

fun DrawScope.oval(c: Color, x: Float, y: Float, w: Float, h: Float) = drawOval(c, Offset(x, y), Size(w, h))
fun poly(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close()
}

@Composable
fun Logo(c: Color, girl: Boolean, size: Dp, m: Modifier = Modifier) = Canvas(m.size(size)) {
    val s = this.size.width
    oval(c, s * .05f, s * .42f, s * .45f, s * .35f); oval(c, s * .25f, s * .22f, s * .5f, s * .5f)
    oval(c, s * .52f, s * .4f, s * .43f, s * .37f); oval(c, s * .2f, s * .5f, s * .6f, s * .3f)
    if (girl) {
        drawPath(poly(s * .7f, s * .28f, s * .52f, s * .12f, s * .52f, s * .42f), Color(0xFF8B2EFF))
        drawPath(poly(s * .7f, s * .28f, s * .9f, s * .12f, s * .9f, s * .42f), Color(0xFF8B2EFF))
        drawCircle(Color.White, s * .05f, Offset(s * .71f, s * .28f))
    } else drawPath(poly(s * .55f, s * .28f, s * .36f, s * .55f, s * .5f, s * .55f, s * .43f, s * .78f, s * .66f, s * .47f, s * .52f, s * .47f), Color.White)
}

@Composable
fun Scene(c: Color, girl: Boolean, figure: Boolean, theme: Int) {
    val t by rememberInfiniteTransition(label = "w").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width; val h = size.height
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = .5f), Color.Transparent), Offset(w * .65f, h * .3f), w * .8f), w * .8f, Offset(w * .65f, h * .3f))
        for (i in 0..40) {
            val x = (i * 137 % 100) / 100f * w
            val f = (i * 61 % 100) / 100f
            when (theme) {
                1 -> { val y = (f + t * 5) % 1f * h; drawLine(c, Offset(x, y), Offset(x - 6, y + 35), 3f) }
                2 -> drawCircle(c.copy(alpha = .5f), 8f + i % 5 * 4, Offset(x, (f + t) % 1f * h), style = Stroke(2f))
                4 -> drawLine(c, Offset((f + t * 4) % 1f * w, h * .8f + i * 4), Offset((f + t * 4) % 1f * w + 60, h * .8f + i * 4), 4f)
                else -> drawCircle(c.copy(alpha = .6f), if (theme == 3) 7f else 4f, Offset(x, (f + 1f - t) % 1f * h))
            }
        }
        if (!figure) return@Canvas
        drawCircle(c.copy(alpha = .75f), w * .32f, Offset(w * .65f, h * .32f))
        if (theme == 0) for (i in 0..5) {
            val x = ((i * .19f + t) % 1f) * w; val y = h * (.14f + (i % 3) * .05f)
            drawPath(poly(x, y, x - 30, y - 18, x - 10, y + 6, x + 10, y + 6, x + 30, y - 18), Color.Black)
        }
        val cx = w * .68f
        val body = if (girl) poly(cx - w * .08f, h * .4f, cx + w * .08f, h * .4f, cx + w * .05f, h * .52f, cx + w * .24f, h * .85f, cx - w * .24f, h * .85f, cx - w * .05f, h * .52f)
            else poly(cx - w * .18f, h * .42f, cx, h * .39f, cx + w * .18f, h * .42f, cx + w * .14f, h * .85f, cx - w * .14f, h * .85f)
        val rim = Color.White.copy(alpha = .7f)
        if (girl) { oval(Color.Black, cx - w * .13f, h * .27f, w * .26f, h * .24f); drawOval(rim, Offset(cx - w * .13f, h * .27f), Size(w * .26f, h * .24f), style = Stroke(3f)) }
        drawPath(body, Color.Black); drawPath(body, rim, style = Stroke(3f))
        oval(Color.Black, cx - w * .085f, h * .28f, w * .17f, h * .11f)
        if (!girl) {
            drawPath(poly(cx - w * .05f, h * .4f, cx + w * .05f, h * .4f, cx, h * .5f), Color.White)
            drawPath(poly(cx - w * .012f, h * .4f, cx + w * .012f, h * .4f, cx + w * .02f, h * .47f, cx, h * .49f, cx - w * .02f, h * .47f), Color.Black)
        }
        for (dx in listOf(-.045f, .015f)) oval(Color.White, cx + w * dx, h * .33f, w * .03f, h * .006f)
    }
}
