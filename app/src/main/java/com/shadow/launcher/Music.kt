package com.shadow.launcher

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

class Song(val title: String, val artist: String, val uri: Uri)

object Player {
    private var mp: MediaPlayer? = null
    var songs = listOf<Song>()
    var index by mutableIntStateOf(-1)
    var playing by mutableStateOf(false)
    var shuffle by mutableStateOf(false)
    val position get() = mp?.currentPosition ?: 0
    val duration get() = mp?.duration ?: 0

    fun play(c: Context, i: Int) {
        if (songs.isEmpty()) return
        mp?.release()
        index = (i + songs.size) % songs.size
        val app = c.applicationContext
        mp = runCatching {
            MediaPlayer().apply {
                setDataSource(app, songs[index].uri)
                prepare()
                start()
                setOnCompletionListener { next(app) }
            }
        }.getOrNull()
        playing = mp != null
    }
    fun next(c: Context) = play(c, if (shuffle) songs.indices.random() else index + 1)
    fun toggle() {
        val m = mp ?: return
        if (m.isPlaying) m.pause() else m.start()
        playing = m.isPlaying
    }
    fun seek(ms: Int) { mp?.seekTo(ms) }
}

fun Context.songs(): List<Song> {
    val out = mutableListOf<Song>()
    val base = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    contentResolver.query(base, arrayOf("_id", "title", "artist"), "is_music != 0", null, "date_added ASC")?.use {
        while (it.moveToNext())
            out.add(Song(it.getString(1) ?: "Unknown", it.getString(2) ?: "Unknown", ContentUris.withAppendedId(base, it.getLong(0))))
    }
    return out
}

fun time(ms: Int) = "%d:%02d".format(ms / 60000, ms / 1000 % 60)

@Composable
fun ColumnScope.MusicScreen(accent: Color, girl: Boolean) {
    val ctx = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
    var allowed by remember { mutableStateOf(ctx.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }
    var list by remember { mutableStateOf(listOf<Song>()) }
    var pos by remember { mutableIntStateOf(0) }
    LaunchedEffect(allowed) {
        if (allowed) { list = ctx.songs(); if (Player.index < 0) Player.songs = list } else ask.launch(permission)
    }
    LaunchedEffect(Unit) { while (true) { pos = Player.position; delay(500) } }

    Logo(accent, girl, 110.dp, Modifier.align(Alignment.CenterHorizontally))
    val now = Player.songs.getOrNull(Player.index)
    T(now?.title ?: "Shadow Music", 20, bold = true)
    T(now?.artist ?: "${list.size} songs", 13, accent)
    Slider(pos.toFloat(), { Player.seek(it.toInt()); pos = it.toInt() },
        valueRange = 0f..maxOf(Player.duration, 1).toFloat(),
        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
    T("${time(pos)} / ${time(Player.duration)}", 12)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
        Btn("⇄", if (Player.shuffle) "On" else "Off", accent) { Player.shuffle = !Player.shuffle }
        Btn("⏮", "", accent) { Player.play(ctx, Player.index - 1) }
        Btn(if (Player.playing) "⏸" else "▶", "", accent) { if (Player.index < 0) Player.play(ctx, 0) else Player.toggle() }
        Btn("⏭", "", accent) { Player.next(ctx) }
    }
    if (!allowed) TextButton({ ask.launch(permission) }) { Text("Allow music access", color = accent) }
    LazyColumn(Modifier.weight(1f)) {
        itemsIndexed(list) { i, s ->
            Column(Modifier.fillMaxWidth().clickable { Player.songs = list; Player.play(ctx, i) }.padding(vertical = 10.dp)) {
                Text(s.title, color = if (now?.uri == s.uri) accent else Color.White, maxLines = 1)
                Text(s.artist, color = Color.Gray, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}
