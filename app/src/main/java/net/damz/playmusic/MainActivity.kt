package net.damz.playmusic

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.core.view.setPadding
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null
    private lateinit var status: TextView
    private val pickAudio = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            playAudio(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24)
            setBackgroundColor(0xFF101116.toInt())
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_damz_music)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Damz Music logo"
        }
        val title = TextView(this).apply {
            text = "DAMZ MUSIC"
            textSize = 28f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "Pemutar musik ringan • Audio saja"
            textSize = 14f
            setTextColor(0xFFB8BBC7.toInt())
            gravity = Gravity.CENTER
        }
        val search = EditText(this).apply {
            hint = "Cari lagu di YouTube / YouTube Music"
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFF858895.toInt())
            setSingleLine(true)
        }
        val searchButton = Button(this).apply {
            text = "Cari di YouTube"
            setOnClickListener {
                val q = search.text.toString().trim()
                if (q.isNotEmpty()) {
                    val url = "https://www.youtube.com/results?search_query=" + Uri.encode(q)
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        }
        val musicButton = Button(this).apply {
            text = "Cari di YouTube Music"
            setOnClickListener {
                val q = search.text.toString().trim()
                if (q.isNotEmpty()) {
                    val url = "https://music.youtube.com/search?q=" + Uri.encode(q)
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        }
        val localButton = Button(this).apply {
            text = "Pilih MP3 dari HP"
            setOnClickListener { pickAudio.launch(arrayOf("audio/*")) }
        }
        status = TextView(this).apply {
            text = "Belum ada lagu diputar"
            textSize = 15f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        val play = Button(this).apply {
            text = "Play / Pause"
            setOnClickListener {
                player?.let { p ->
                    if (p.isPlaying) p.pause() else p.play()
                    status.text = if (p.isPlaying) "Sedang diputar" else "Dijeda"
                }
            }
        }
        controls.addView(play)
        root.addView(logo, LinearLayout.LayoutParams(120, 120).apply { gravity = Gravity.CENTER; topMargin = 12 })
        listOf(title, subtitle, search, searchButton, musicButton, localButton, status, controls).forEach {
            root.addView(it, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = 14
            })
        }
        setContentView(root)
    }

    private fun playAudio(uri: Uri) {
        player?.apply {
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            play()
        }
        status.text = uri.lastPathSegment ?: "Memutar audio lokal"
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
