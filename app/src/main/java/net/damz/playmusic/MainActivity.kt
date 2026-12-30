package net.damz.playmusic

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import android.app.AlertDialog
import androidx.core.view.setPadding
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class MainActivity : ComponentActivity() {
    private val bg = 0xFF101116.toInt()
    private val panel = 0xFF1B1D26.toInt()
    private val purple = 0xFF9B5CFF.toInt()
    private val white = 0xFFF7F5FF.toInt()
    private val muted = 0xFFAAA8B8.toInt()
    private val executor = Executors.newSingleThreadExecutor()
    private var player: ExoPlayer? = null
    private lateinit var root: LinearLayout
    private lateinit var contentArea: FrameLayout
    private lateinit var miniTitle: TextView
    private lateinit var searchInput: EditText
    private var currentTitle = "Belum ada lagu diputar"
    private var currentVideoId: String? = null
    private var currentLocal = false
    private var webView: WebView? = null
    private val prefs by lazy { getSharedPreferences("damz_music", MODE_PRIVATE) }

    private data class Video(val id: String, val title: String, val channel: String, val thumbnail: String)

    private val pickAudio = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            playLocal(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        buildShell()
        showHome()
    }

    private fun buildShell() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(18)
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = TextView(this).apply {
            text = "DAMZ MUSIC"
            textSize = 23f
            setTextColor(white)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
        }
        val settings = TextView(this).apply {
            text = "⚙"
            textSize = 25f
            setTextColor(white)
            gravity = Gravity.CENTER
            setOnClickListener { showApiKeyDialog() }
        }
        top.addView(brand, LinearLayout.LayoutParams(0, 54, 1f))
        top.addView(settings, LinearLayout.LayoutParams(48, 54))
        root.addView(top)
        contentArea = FrameLayout(this)
        root.addView(contentArea, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val mini = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(12)
            setBackgroundColor(panel)
            setOnClickListener { if (currentVideoId != null) showPlayer(currentVideoId!!, currentTitle) else if (currentLocal) showLocalPlayer() }
        }
        miniTitle = TextView(this).apply {
            text = currentTitle
            textSize = 13f
            setTextColor(white)
            maxLines = 1
        }
        val miniPlay = TextView(this).apply {
            text = "  ▶  "
            textSize = 18f
            setTextColor(purple)
            setOnClickListener { player?.let { if (it.isPlaying) it.pause() else it.play() } }
        }
        mini.addView(miniTitle, LinearLayout.LayoutParams(0, 42, 1f))
        mini.addView(miniPlay)
        root.addView(mini, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 48).apply { topMargin = 8 })
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 6, 0, 0)
        }
        nav.addView(navItem("⌂\nBeranda") { showHome() }, LinearLayout.LayoutParams(0, 54, 1f))
        nav.addView(navItem("⌕\nCari") { showSearch() }, LinearLayout.LayoutParams(0, 54, 1f))
        nav.addView(navItem("♫\nKoleksi") { showLibrary() }, LinearLayout.LayoutParams(0, 54, 1f))
        root.addView(nav)
        setContentView(root)
    }

    private fun navItem(label: String, action: () -> Unit) = TextView(this).apply {
        text = label
        textSize = 12f
        gravity = Gravity.CENTER
        setTextColor(muted)
        setOnClickListener { action() }
    }

    private fun basePage(): LinearLayout {
        contentArea.removeAllViews()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 10, 0, 8)
        }.also { page ->
            contentArea.addView(page, FrameLayout.LayoutParams(-1, -1))
        }
    }

    private fun heading(text: String) = TextView(this).apply {
        this.text = text
        textSize = 21f
        typeface = android.graphics.Typeface.DEFAULT_BOLD
        setTextColor(white)
        setPadding(0, 12, 0, 8)
    }

    private fun body(text: String) = TextView(this).apply {
        this.text = text
        textSize = 14f
        setTextColor(muted)
        setPadding(0, 4, 0, 8)
    }

    private fun actionButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        setOnClickListener { action() }
    }

    private fun showHome() {
        val page = basePage()
        val scroll = ScrollView(this)
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        inner.addView(heading("Selamat datang 👋"))
        inner.addView(body("Temukan musik dan putar langsung di Damz Music."))
        val search = EditText(this).apply {
            hint = "Cari judul lagu atau nama artis"
            setTextColor(white); setHintTextColor(muted); setSingleLine(true)
            setPadding(14)
            setBackgroundColor(panel)
            setOnEditorActionListener { _, _, _ -> runSearch(text.toString()); true }
        }
        inner.addView(search, LinearLayout.LayoutParams(-1, 52).apply { topMargin = 12 })
        inner.addView(actionButton("Cari musik") { runSearch(search.text.toString()) })
        inner.addView(heading("Jelajahi"))
        val categories = listOf("Pop", "Rock", "Hip-hop", "K-pop", "Dangdut", "Akustik")
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        categories.forEach { genre ->
            val chip = TextView(this).apply {
                text = genre
                textSize = 13f; setTextColor(white); setPadding(14, 10, 14, 10); setBackgroundColor(panel)
                setOnClickListener { showSearch(genre) }
            }
            row.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = 8 })
        }
        inner.addView(ScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(row) }, LinearLayout.LayoutParams(-1, 54))
        inner.addView(heading("Putar musik di perangkat"))
        inner.addView(body("Pilih MP3 atau file audio yang tersimpan di HP."))
        inner.addView(actionButton("Pilih MP3 dari HP") { pickAudio.launch(arrayOf("audio/*")) })
        inner.addView(heading("Pencarian YouTube"))
        inner.addView(body(if (prefs.getString("youtube_api_key", "").isNullOrBlank()) "Tambahkan YouTube Data API key melalui ikon ⚙ untuk menampilkan hasil pencarian di sini." else "Cari video musik, lalu putar dengan pemutar video di dalam aplikasi."))
        scroll.addView(inner)
        page.addView(scroll, LinearLayout.LayoutParams(-1, -1))
    }

    private fun showSearch(prefill: String = "") {
        val page = basePage()
        page.addView(heading("Cari musik"))
        searchInput = EditText(this).apply {
            hint = "Judul lagu, artis, atau album"
            setTextColor(white); setHintTextColor(muted); setSingleLine(true)
            setPadding(14); setBackgroundColor(panel); setText(prefill)
            setOnEditorActionListener { _, _, _ -> runSearch(text.toString()); true }
        }
        page.addView(searchInput, LinearLayout.LayoutParams(-1, 52))
        page.addView(actionButton("Cari di YouTube") { runSearch(searchInput.text.toString()) })
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this)
        scroll.addView(results)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        if (prefill.isNotBlank()) runSearch(prefill, results)
        else results.addView(body("Hasil pencarian akan muncul di sini."))
    }

    private fun runSearch(query: String, target: LinearLayout? = null) {
        if (query.isBlank()) return
        val key = prefs.getString("youtube_api_key", "").orEmpty()
        if (key.isBlank()) {
            showApiKeyDialog()
            return
        }
        val page = if (target == null) {
            showSearch()
            contentArea.getChildAt(0) as LinearLayout
        } else null
        val resultList = target ?: run {
            val scroll = (page!!.getChildAt(page.childCount - 1) as? ScrollView)
            (scroll?.getChildAt(0) as? LinearLayout)
        }
        resultList?.removeAllViews()
        resultList?.addView(body("Mencari “$query”…"))
        executor.execute {
            try {
                val encoded = URLEncoder.encode(query, "UTF-8")
                val url = URL("https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=20&q=$encoded&videoEmbeddable=true&key=$key")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000; readTimeout = 12000; requestMethod = "GET"
                }
                val response = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(response)
                val items = json.optJSONArray("items")
                val videos = mutableListOf<Video>()
                if (items != null) for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    val id = item.getJSONObject("id").optString("videoId")
                    val snippet = item.getJSONObject("snippet")
                    if (id.isNotBlank()) videos.add(Video(id, snippet.optString("title"), snippet.optString("channelTitle"), snippet.optJSONObject("thumbnails")?.optJSONObject("medium")?.optString("url").orEmpty()))
                }
                runOnUiThread {
                    resultList?.removeAllViews()
                    if (videos.isEmpty()) resultList?.addView(body("Tidak ada hasil. Periksa kata kunci atau API key."))
                    videos.forEach { video -> resultList?.addView(videoRow(video)) }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    resultList?.removeAllViews()
                    resultList?.addView(body("Pencarian gagal: ${e.message ?: "periksa koneksi dan API key"}"))
                }
            }
        }
    }

    private fun videoRow(video: Video): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(10); setBackgroundColor(panel)
            setOnClickListener { showPlayer(video.id, video.title) }
        }
        val infoColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        infoColumn.addView(TextView(this).apply { text = video.title; textSize = 14f; setTextColor(white); maxLines = 2 })
        infoColumn.addView(TextView(this).apply { text = video.channel; textSize = 12f; setTextColor(muted) })
        row.addView(TextView(this).apply { text = "▶"; textSize = 25f; setTextColor(purple); gravity = Gravity.CENTER }, LinearLayout.LayoutParams(54, 58))
        row.addView(infoColumn, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(TextView(this).apply { text = "VIDEO"; textSize = 10f; setTextColor(purple) })
        return row
    }

    private fun showPlayer(videoId: String, title: String) {
        currentVideoId = videoId; currentLocal = false; currentTitle = title; miniTitle.text = title
        player?.pause()
        val page = basePage()
        page.addView(heading("Sedang diputar"))
        page.addView(body(title))
        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.mediaPlaybackRequiresUserGesture = true
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            setBackgroundColor(0xFF000000.toInt())
        }
        webView?.destroy()
        webView = web
        page.addView(web, LinearLayout.LayoutParams(-1, 220))
        val html = """<!doctype html><html><body style="margin:0;background:#000"><div id="player"></div><script src="https://www.youtube.com/iframe_api"></script><script>var player;function onYouTubeIframeAPIReady(){player=new YT.Player('player',{width:'100%',height:'220',videoId:'$videoId',playerVars:{playsinline:1,rel:0}});}</script></body></html>"""
        web.loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)
        page.addView(body("Video diputar melalui pemutar YouTube resmi yang tertanam di Damz Music."))
        page.addView(actionButton("Kembali ke hasil pencarian") { showSearch() })
    }

    private fun playLocal(uri: Uri) {
        currentVideoId = null; currentLocal = true
        currentTitle = uri.lastPathSegment ?: "Audio lokal"
        miniTitle.text = currentTitle
        player?.apply { setMediaItem(MediaItem.fromUri(uri)); prepare(); play() }
        showLocalPlayer()
    }

    private fun showLocalPlayer() {
        val page = basePage()
        page.addView(heading("Pemutar audio"))
        page.addView(body(currentTitle))
        page.addView(actionButton("Pilih MP3 / audio lain") { pickAudio.launch(arrayOf("audio/*")) })
        page.addView(actionButton("Play / Pause") { player?.let { if (it.isPlaying) it.pause() else it.play() } })
        page.addView(actionButton("Beranda") { showHome() })
    }

    private fun showLibrary() {
        val page = basePage()
        page.addView(heading("Koleksi"))
        page.addView(body("Putar file audio dari penyimpanan perangkat."))
        page.addView(actionButton("Pilih MP3 dari HP") { pickAudio.launch(arrayOf("audio/*")) })
        page.addView(body("Riwayat dan playlist akan ditambahkan pada tahap berikutnya."))
    }

    private fun showApiKeyDialog() {
        val input = EditText(this).apply {
            hint = "YouTube Data API v3 key"
            setText(prefs.getString("youtube_api_key", ""))
            setSingleLine(true)
        }
        AlertDialog.Builder(this)
            .setTitle("Pengaturan pencarian YouTube")
            .setMessage("Masukkan API key YouTube Data API v3 agar hasil pencarian dapat ditampilkan di Damz Music. API key disimpan di perangkat.")
            .setView(input)
            .setPositiveButton("Simpan") { _, _ ->
                prefs.edit().putString("youtube_api_key", input.text.toString().trim()).apply()
                Toast.makeText(this, "API key disimpan", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onDestroy() {
        webView?.apply { stopLoading(); loadUrl("about:blank"); destroy() }
        webView = null
        player?.release(); player = null
        executor.shutdownNow()
        super.onDestroy()
    }
}
