package com.zyrovent.glauncher.audio

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.annotation.Keep

/**
 * Motor de GMusic basado en WebView.
 *
 * Carga el reproductor incrustado de YouTube (`/embed/<id>`) en una WebView de
 * 1 dp que no se ve, y le inyecta CSS y JS para:
 *
 *  - ocultar toda la interfaz del reproductor (títulos, botones, pantallas de
 *    pausa y de fin de vídeo), dejando solo el elemento `<video>`;
 *  - saltar los anuncios en cuanto aparecen;
 *  - reenviar a la app el estado real de reproducción, la posición y la
 *    duración, de modo que la pantalla de GMusic funciona igual que antes.
 *
 * La ventaja frente a resolver la URL de audio a mano es que firma y caducidad
 * los gestiona el propio reproductor de YouTube, así que no hay fallos de
 * `403` ni de "inicia sesión para confirmar que no eres un bot".
 *
 * Los comandos (play, pausa, seek, volumen) se mandan con `evaluateJavascript`
 * sobre `window.__gm`, que la inyección deja disponible.
 */
object GMusicWeb {

    private const val TAG = "GMusicWeb"

    private const val UA =
        "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) " +
            "Chrome/121.0.0.0 Mobile Safari/537.36"

    private val handler = Handler(Looper.getMainLooper())

    private var web: WebView? = null
    private var video: String? = null
    private var inyectado = false

    @Volatile private var segundos = 0
    @Volatile private var duracion = 0
    @Volatile private var sonando = false
    @Volatile private var volumenActual = 1f
    @Volatile private var reintentos = 0
    /** Hay un anuncio en curso: sus eventos y su duración no son los del tema. */
    @Volatile private var enAnuncio = false

    /** Avisos de audio congelado seguidos: al segundo se recarga el vídeo. */
    private var atascos = 0
    /** Recargas hechas por haberse ido la página a otro sitio (tema, consentimiento). */
    private var recargasPagina = 0
    /** Vigilante del audio: si el vídeo se queda mudo, lo rescata. */
    private var vigilante: Runnable? = null

    /** URL de audio que la propia WebView está usando (para ExoPlayer). */
    @Volatile private var audioCapturado: com.zyrovent.glauncher.data.PistaAudio? = null
    @Volatile private var capturadoEsAudio: Boolean = false

    /** Guarda una URL de googlevideo; las de audio puro tienen prioridad. */
    private fun guardarAudio(url: String, agente: String, esAudio: Boolean) {
        // Las URLs SABR que usa la WebView no sirven para ExoPlayer (no son un
        // archivo MP4 normal): se ignora y se resuelve el audio por la API.
        if (url.contains("sabr=1") || !url.contains("itag=")) return
        if (!esAudio && capturadoEsAudio) return
        // La WebView pide trozos con &range=...&rn=...; ExoPlayer necesita la
        // URL completa (él ya manda su propia cabecera Range).
        val limpia = url
            .replace(Regex("([?&])(range|rn)=[^&]*"), "$1")
            .replace(Regex("[?&]+"), { m -> if (m.value.startsWith("?")) "?" else "&" })
            .trimEnd('&', '?')
        val esWebm = limpia.contains("webm") || limpia.contains("opus")
        val mime = Regex("mime=([^&]+)").find(url)?.groupValues?.get(1)
        val itag = Regex("itag=([^&]+)").find(url)?.groupValues?.get(1)
        val claves = url.substringAfter("?", "").split("&").take(30)
            .joinToString(",") { it.substringBefore("=") }
        Log.i(TAG, "Audio capturado: audio=$esAudio mime=$mime itag=$itag len=${limpia.length} claves=$claves")
        audioCapturado = com.zyrovent.glauncher.data.PistaAudio(
            url = limpia,
            mimeType = if (esWebm) "audio/webm" else "audio/mp4",
            bitrate = 128_000,
            duracionSeg = duracion.toLong(),
            esOpus = esWebm,
            agente = agente
        )
        capturadoEsAudio = esAudio
    }

    /** Pista de audio válida capturada de las peticiones de la WebView. */
    fun pistaCapturada(): com.zyrovent.glauncher.data.PistaAudio? = audioCapturado

    /** Crea (una sola vez) la WebView que reproduce la música. */
    @SuppressLint("SetJavaScriptEnabled")
    fun crear(contexto: Context): WebView {
        web?.let { existente ->
            // La WebView es única para toda la app, pero Android no deja que una
            // vista tenga dos padres. Si Compose vuelve a montar el AndroidView
            // (por ejemplo al recrearse la actividad) hay que soltarla antes de
            // devolverla; si no, el compositor lanza
            // «The specified child already has a parent» y la app se cerraba
            // dejando la pantalla en negro.
            (existente.parent as? android.view.ViewGroup)?.removeView(existente)
            return existente
        }
        val vista = WebView(contexto.applicationContext).apply {
            setBackgroundColor(Color.BLACK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                // Evita que Android estrangule o mate el proceso de la WebView
                // cuando la pantalla se apaga o la Activity pasa a segundo plano.
                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, false)
            }
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                // Sin esto Chrome exige un toque para arrancar el audio.
                mediaPlaybackRequiresUserGesture = false
                userAgentString = UA
                cacheMode = WebSettings.LOAD_DEFAULT
                // Solo interesa el sonido: no gastamos datos en miniaturas.
                blockNetworkImage = true
                loadsImagesAutomatically = false
            }
            addJavascriptInterface(Puente, "GM")
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {

                /** Si el proceso de render de Chrome muere (poca memoria, ANR),
                 *  la WebView queda inservible: se suelta y se avisa al motor
                 *  para que use el audio directo en vez de quedarse en negro. */
                override fun onRenderProcessGone(
                    vista2: WebView,
                    detalle: android.webkit.RenderProcessGoneDetail
                ): Boolean {
                    Log.w(TAG, "El proceso de la WebView murió: se pasa al audio directo")
                    runCatching { (vista2.parent as? android.view.ViewGroup)?.removeView(vista2) }
                    runCatching { vista2.destroy() }
                    if (web === vista2) web = null
                    inyectado = false
                    sonando = false
                    GMusicEngine.report("error")
                    return true
                }

                override fun shouldOverrideUrlLoading(
                    vista2: WebView,
                    peticion: WebResourceRequest
                ): Boolean {
                    val host = peticion.url.host.orEmpty()
                    val permitido = host.endsWith("youtube.com") ||
                        host.endsWith("youtu.be") ||
                        host.endsWith("googlevideo.com") ||
                        host.endsWith("google.com")
                    return !permitido
                }

                /** Captura la URL de audio que YouTube pide para poder pasársela
                 *  a ExoPlayer cuando la app queda en segundo plano. */
                override fun shouldInterceptRequest(
                    vista2: WebView,
                    peticion: WebResourceRequest
                ): android.webkit.WebResourceResponse? {
                    val enlace = peticion.url.toString()
                    if (enlace.contains("googlevideo.com/videoplayback")) {
                        val cabeceras = peticion.requestHeaders.orEmpty()
                        val agente = cabeceras["User-Agent"] ?: UA
                        val esAudio = enlace.contains("mime=audio")
                        guardarAudio(enlace, agente, esAudio)
                    }
                    return null
                }

                override fun onPageFinished(vista2: WebView, url: String?) {
                    if (url == null || url.startsWith("about:")) return
                    val id = video
                    // YouTube a veces se va sola a otra página (aviso de tema
                    // oscuro, consentimiento, «abrir en la app»…). Ahí ya no
                    // hay <video> y la WebView se quedaba cargando para
                    // siempre con la canción «sonando». Si la página dejó de
                    // ser la del vídeo, se vuelve a ella.
                    val esElVideo = id != null && url.contains(id)
                    if (id != null && !esElVideo && recargasPagina < 2) {
                        recargasPagina++
                        Log.i(TAG, "La página se fue a $url; volviendo al vídeo $id")
                        handler.postDelayed({ if (video == id) cargar(id, mantenerPosicion = false) }, 400)
                        return
                    }
                    inyectado = false
                    inyectar(vista2, 0)
                }

                override fun onReceivedError(
                    vista2: WebView,
                    peticion: WebResourceRequest,
                    error: WebResourceError
                ) {
                    if (!peticion.isForMainFrame) return
                    Log.w(TAG, "No cargó el reproductor: ${error.description}")
                    // Un fallo de red momentáneo no debe dejar GMusic sin sonido:
                    // se reintenta una vez antes de rendirse.
                    val id = video
                    if (id != null && reintentos < 1) {
                        reintentos++
                        handler.postDelayed({ if (video == id) cargar(id) }, 1200)
                    } else {
                        GMusicEngine.report("error")
                    }
                }
            }
            web = this
        }
        return vista
    }

    /** Diálogo de inicio de sesión de Google/YouTube en curso. */
    private var dialogoLogin: Dialog? = null

    /**
     * Abre una pantalla para iniciar sesión con una cuenta de Google.
     *
     * La sesión se guarda en las cookies de la WebView, que también usa
     * [com.zyrovent.glauncher.data.YouTubeAudio] para hablar con Innertube.
     * Así YouTube deja de pedir «confirma que no eres un bot».
     */
    @SuppressLint("SetJavaScriptEnabled")
    fun abrirLogin(contexto: Context, cuenta: String? = null) {
        handler.post {
            if (dialogoLogin?.isShowing == true) return@post
            val ctx = contexto
            val densidad = ctx.resources.displayMetrics.density
            fun dp(valor: Int) = (valor * densidad + 0.5f).toInt()

            val webLogin = WebView(ctx).apply {
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    userAgentString = UA
                }
                setBackgroundColor(Color.BLACK)
                webViewClient = WebViewClient()
                val pista = cuenta?.let {
                    "&login_hint=" + android.net.Uri.encode(it)
                }.orEmpty()
                loadUrl(
                    "https://accounts.google.com/ServiceLogin?service=youtube" +
                        "&continue=https%3A%2F%2Fm.youtube.com%2F&hl=es$pista"
                )
            }

            val titulo = TextView(ctx).apply {
                text = "Iniciar sesión en YouTube"
                setTextColor(Color.WHITE)
                textSize = 16f
                setPadding(dp(14), dp(12), dp(8), dp(12))
            }
            val cerrar = Button(ctx).apply {
                text = "Cerrar"
                setOnClickListener { dialogoLogin?.dismiss() }
            }
            val barra = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(Color.parseColor("#1D1B24"))
                addView(
                    titulo,
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
                addView(
                    cerrar,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
            }
            val raiz = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundColor(Color.parseColor("#131218"))
                addView(
                    barra,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )
                )
                addView(
                    webLogin,
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
                )
            }

            val dialogo = Dialog(ctx, android.R.style.Theme_Black_NoTitleBar_Fullscreen).apply {
                setContentView(raiz)
                setOnDismissListener {
                    runCatching { webLogin.destroy() }
                    dialogoLogin = null
                }
            }
            dialogoLogin = dialogo
            dialogo.show()
        }
    }

    /** ¿La WebView ya tiene cargado y en marcha este vídeo? */
    fun estaCargado(videoId: String): Boolean =
        web != null && video == videoId && inyectado

    /**
     * Mantiene la WebView y sus timers activos cuando la app pasa a segundo
     * plano o la pantalla se apaga. Chrome pausa los timers de las páginas
     * ocultas y YouTube se autopausa al perder visibilidad; por eso también
     * se le pide al reproductor que siga sonando si el usuario lo dejó play.
     */
    fun mantenerActiva() {
        handler.post {
            web?.let { v ->
                runCatching {
                    v.onResume()
                    v.resumeTimers()
                }
                if (video != null) {
                    js("(function(){try{if(window.__gmDeseo&&window.__gm&&!window.__gmEnAnuncio&&window.__gmRecuperar){window.__gmRecuperar();}}catch(e){}})()")
                }
            }
        }
    }

    /** Carga una canción y arranca sola. */
    fun cargar(videoId: String, mantenerPosicion: Boolean = false) {
        val vista = web
        if (vista == null) {
            GMusicEngine.report("error")
            return
        }
        video = videoId
        audioCapturado = null
        capturadoEsAudio = false
        reintentos = 0
        inyectado = false
        atascos = 0
        enAnuncio = false
        recargasPagina = 0
        if (!mantenerPosicion) {
            segundos = 0
            duracion = 0
        }
        sonando = false
        arrancarVigilante()
        // Se limpia el estado antes de avisar: un StateFlow no emite dos veces
        // el mismo valor y la espera del motor se quedaba colgada.
        GMusicEngine.report("")
        GMusicEngine.report("buffering")
        vista.post {
            // Se usa la página normal de YouTube (no el reproductor incrustado):
            // el embed falla a menudo (vídeo no disponible, error de origen) y
            // dejaba GMusic cargando para siempre. La página de siempre suena
            // igual y el CSS/JS solo deja el <video>.
            val volverA = if (mantenerPosicion && segundos > 1) "&t=${segundos}s" else ""
            vista.loadUrl(
                "https://m.youtube.com/watch?v=$videoId&autoplay=1&playsinline=1$volverA"
            )
        }
    }

    fun pausar() {
        sonando = false
        js("window.__gm && window.__gm.pause()")
    }

    fun reanudar() {
        js("window.__gm && window.__gm.play()")
    }

    /** Última posición conocida del vídeo en la WebView. */
    fun cargadoId(): String? = video

    fun detener() {
        sonando = false
        segundos = 0
        video = null
        inyectado = false
        atascos = 0
        enAnuncio = false
        pararVigilante()
        web?.post { web?.loadUrl("about:blank") }
    }

    fun buscar(segundos: Long) {
        js("window.__gm && window.__gm.seek(${segundos.coerceAtLeast(0L)})")
    }

    fun volumen(valor: Float) {
        volumenActual = valor.coerceIn(0f, 1f)
        js("window.__gm && window.__gm.vol(${volumenActual})")
    }

    fun isPlaying(): Boolean = sonando

    fun posicionSeg(): Int = segundos

    fun duracionSeg(): Int = duracion

    /**
     * Vigilante del audio.
     *
     * El fallo típico de GMusic era que el `<video>` de YouTube se quedaba
     * mudo mientras la interfaz seguía diciendo que sonaba. Cada 5 s se mira si
     * la posición avanzó: si no, se le da un empujón y, si sigue igual, se
     * recarga el vídeo en el segundo donde estaba.
     */
    private fun arrancarVigilante() {
        pararVigilante()
        var ultimaPos = -1
        var quieto = 0
        val tarea = object : Runnable {
            override fun run() {
                val id = video
                if (id == null) return
                if (sonando && !enAnuncio) {
                    if (segundos == ultimaPos) {
                        quieto++
                        if (quieto == 1) recuperar()
                        if (quieto >= 3) {
                            Log.i(TAG, "El audio lleva 15 s parado: recargando el vídeo")
                            quieto = 0
                            cargar(id, mantenerPosicion = true)
                            return
                        }
                    } else {
                        quieto = 0
                    }
                    ultimaPos = segundos
                }
                handler.postDelayed(this, 5000)
            }
        }
        vigilante = tarea
        handler.postDelayed(tarea, 8000)
    }

    private fun pararVigilante() {
        vigilante?.let { handler.removeCallbacks(it) }
        vigilante = null
    }

    /** Pide al JS que desatasque el vídeo sin perder la posición. */
    fun recuperar() {
        js("window.__gmRecuperar && window.__gmRecuperar()")
    }

    fun release() {
        pararVigilante()
        handler.removeCallbacksAndMessages(null)
        web?.destroy()
        web = null
        video = null
    }

    private fun js(codigo: String) {
        web?.post { runCatching { web?.evaluateJavascript(codigo, null) } }
    }

    /**
     * Mete el CSS y el JS en la página del reproductor. Se reintenta hasta que
     * el `<video>` exista (YouTube tarda en montarlo), con un tope de ~24 s.
     */
    private fun inyectar(vista: WebView, intento: Int) {
        if (inyectado) return
        if (intento > 60) {
            Log.w(TAG, "El reproductor no apareció para $video")
            GMusicEngine.report("error")
            return
        }
        val guion = GUION.replace("__VOL__", volumenActual.toString())
        vista.evaluateJavascript(guion, ValueCallback { resultado ->
            if (resultado != null && resultado.contains("ok")) {
                inyectado = true
            } else if (resultado != null && resultado.contains("ya")) {
                inyectado = true
            } else {
                handler.postDelayed({ inyectar(vista, intento + 1) }, 400)
            }
        })
    }

    /** Puente `GM.evento(tipo, posicion, duracion)` que llama el JS inyectado. */
    @Keep
    private object Puente {

        /** El JS encuentra en `performance` la URL de audio que suena. */
        @JavascriptInterface
        fun urlAudio(url: String?) {
            if (url.isNullOrBlank()) return
            if (!url.contains("googlevideo.com/videoplayback")) return
            guardarAudio(url, UA, url.contains("mime=audio"))
        }

        @JavascriptInterface
        fun evento(tipo: String?, posicion: Double, dur: Double) {
            if (dur > 0) {
                val nueva = dur.toInt()
                if (nueva != duracion) {
                    duracion = nueva
                    GMusicEngine.reportDuration(nueva)
                }
            }
            when (tipo) {
                // Un anuncio no debe contar como reproducción ni cambiar la
                // duración: es lo que cortaba la canción a mitad.
                "anuncio" -> {
                    enAnuncio = true
                    atascos = 0
                }
                "fin-anuncio" -> {
                    enAnuncio = false
                    atascos = 0
                }
                "playing" -> {
                    sonando = true
                    atascos = 0
                    GMusicEngine.report("playing")
                }

                // El JS avisa de que el vídeo no avanza: si se repite, se
                // recarga la página del vídeo en el mismo segundo.
                "atorado" -> {
                    if (enAnuncio) return
                    atascos++
                    if (atascos >= 2) {
                        atascos = 0
                        val id = video
                        if (id != null) handler.post { cargar(id, mantenerPosicion = true) }
                    }
                }
                "pause" -> {
                    sonando = false
                    GMusicEngine.report("paused")
                }
                "waiting" -> GMusicEngine.report("buffering")
                "ended" -> {
                    sonando = false
                    GMusicEngine.report("ended")
                }
                "error" -> {
                    sonando = false
                    GMusicEngine.report("error")
                }
                "position" -> {
                    val nueva = posicion.toInt().coerceAtLeast(0)
                    if (nueva != segundos) {
                        segundos = nueva
                        GMusicEngine.reportPosition(nueva)
                    }
                }
            }
        }
    }

    /**
     * CSS + JS inyectado en el reproductor incrustado.
     *
     * El CSS esconde todo lo que no sea el vídeo; el JS engancha los eventos
     * del `<video>` al puente, intenta arrancar sin sonido si el navegador
     * bloquea el autoplay, y va saltando anuncios.
     */
    private val GUION = """
        (function () {
          if (window.__gm) return 'ya';
          // La página debe creerse siempre visible: al minimizar el launcher el
          // navegador marca la pestaña como oculta y YouTube pausa el vídeo.
          try {
            Object.defineProperty(document, 'hidden', { configurable: true, get: function () { return false; } });
            Object.defineProperty(document, 'webkitHidden', { configurable: true, get: function () { return false; } });
            Object.defineProperty(document, 'visibilityState', { configurable: true, get: function () { return 'visible'; } });
            Object.defineProperty(document, 'webkitVisibilityState', { configurable: true, get: function () { return 'visible'; } });
          } catch (e) {}
          // Vídeo bloqueado o no disponible: se avisa ya para no esperar 24 s.
          if (document.querySelector('#error-screen,.ytp-error,.ytp-error-content-wrap,' +
              '.ytp-error-content,.yt-player-error-message-renderer')) {
            try { GM.evento('error', 0, 0); } catch (e) {}
            return 'ya';
          }
          var v = document.querySelector('video');
          if (!v) return 'sin-video';
          var css = document.createElement('style');
          css.type = 'text/css';
          css.appendChild(document.createTextNode(
            'html,body{margin:0!important;padding:0!important;background:#000!important;overflow:hidden!important}' +
            '.ytp-chrome-bottom,.ytp-chrome-top,.ytp-gradient-bottom,.ytp-gradient-top,.ytp-pause-overlay,' +
            '.ytp-large-play-button,.ytp-cued-thumbnail-overlay,.ytp-ad-overlay-container,.ytp-ad-overlay-slot,' +
            '.ytp-ad-module,.ytp-paid-content-overlay,.ytp-title,.ytp-share-panel,.ytp-ce-element,' +
            '.ytp-endscreen-content,.ytp-watermark,.ytp-persistent-progress-bar-container,.ytp-bezel,' +
            '.ytp-flyout-cta,.ytp-suggested-action,.ytp-popup,.ytp-tooltip,.ytp-chrome-top-buttons,' +
            '.ytp-cards-teaser,.ytp-scroll-min,.ytp-miniplayer-button,.ytp-settings-button,' +
            '#masthead-container,#player-ads,ytm-promo,.ytm-promo,.app-install-button,' +
            'ytm-consent-bump-renderer,.consent-bump-v2-lightbox,tp-yt-paper-dialog,' +
            '#consent-bump,ytm-notification-action-renderer,.mobile-upsell-button,' +
            '#movie_player .ytp-chrome-top,.annotation,.iv-branding{display:none!important;visibility:hidden!important;opacity:0!important}' +
            'video{position:fixed!important;top:0!important;left:0!important;width:100vw!important;' +
            'height:100vh!important;object-fit:cover!important;background:#000!important}'
          ));
          (document.head || document.documentElement).appendChild(css);

          // ¿Está sonando un anuncio? Mientras dura, YouTube usa el mismo
          // <video>, así que su posición, duración y sus eventos no son los de
          // la canción: no hay que reenviarlos a la app ni recargar nada.
          function enAnuncio() {
            try {
              if (document.querySelector('.ad-showing,.ad-interrupting,.ytp-ad-player-overlay,' +
                  '.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button')) return true;
              var reproductor = document.getElementById('movie_player');
              return !!(reproductor && reproductor.classList.contains('ad-showing'));
            } catch (e) { return false; }
          }

          function avisar(tipo) {
            // Todo lo que pasa durante un anuncio es del anuncio, no de la
            // canción: si se reenvía, la app cambia de tema o se queda con la
            // duración del anuncio.
            if (enAnuncio()) return;
            try {
              GM.evento(tipo, v.currentTime || 0, isFinite(v.duration) ? v.duration : 0);
            } catch (e) {}
          }

          // El jugador quiere que suene aunque el juego pida el foco de audio:
          // Minecraft se lo quita al arrancar y YouTube pausaba sola.
          window.__gmDeseo = true;
          window.__gmVol = __VOL__;
          v.muted = false;
          v.volume = __VOL__;
          var arranque = v.play();
          if (arranque && arranque.catch) {
            arranque.catch(function () {
              v.muted = true;
              var silencioso = v.play();
              if (silencioso && silencioso.then) {
                silencioso.then(function () {
                  setTimeout(function () { v.muted = false; v.volume = __VOL__; }, 700);
                }).catch(function () {});
              }
            });
          }

          v.addEventListener('playing', function () { avisar('playing'); }, true);
          v.addEventListener('play', function () { avisar('playing'); }, true);
          v.addEventListener('pause', function () { avisar('pause'); }, true);
          v.addEventListener('waiting', function () { avisar('waiting'); }, true);
          v.addEventListener('ended', function () { window.__gmDeseo = false; avisar('ended'); }, true);
          v.addEventListener('error', function () { avisar('error'); }, true);
          v.addEventListener('loadedmetadata', function () { avisar('position'); }, true);
          v.addEventListener('durationchange', function () { avisar('position'); }, true);

          setInterval(function () { if (!v.paused) avisar('position'); }, 1000);

          // Avisa de la URL real que está descargando el reproductor para
          // poder pasarla a ExoPlayer en segundo plano.
          var ultimaAudio = '';
          setInterval(function () {
            try {
              var recursos = performance.getEntriesByType('resource');
              var audio = '', video = '';
              for (var i = 0; i < recursos.length; i++) {
                var u = recursos[i].name || '';
                if (u.indexOf('googlevideo.com/videoplayback') >= 0) {
                  if (u.indexOf('mime=audio') >= 0) audio = u;
                  else if (!video) video = u;
                }
              }
              var elegida = audio || video;
              if (elegida && elegida !== ultimaAudio) {
                ultimaAudio = elegida;
                try { GM.urlAudio(elegida); } catch (e) {}
              }
            } catch (e) {}
          }, 2000);

          // Desatasco: si el vídeo dice estar reproduciendo pero la posición no
          // avanza (el audio se quedó mudo y la barra seguía corriendo), se le
          // da un empujón y se avisa a la app.
          var ultimoTiempo = -1, congelado = 0;
          setInterval(function () {
            try {
              // Durante un anuncio el vídeo bufferea a menudo: recargarlo
              // cortaba la canción, así que aquí no se toca nada.
              if (enAnuncio()) { congelado = 0; ultimoTiempo = v.currentTime; return; }
              if (v.paused) { congelado = 0; ultimoTiempo = v.currentTime; return; }
              if (Math.abs((v.currentTime || 0) - ultimoTiempo) < 0.05 && v.readyState < 3) {
                congelado++;
                if (congelado >= 3) {
                  congelado = 0;
                  try { GM.evento('atorado', v.currentTime || 0, v.duration || 0); } catch (e) {}
                  window.__gmRecuperar();
                }
              } else {
                congelado = 0;
              }
              ultimoTiempo = v.currentTime;
            } catch (e) {}
          }, 1000);

          // Recuperar sin perder el segundo: si hace falta se recarga el vídeo
          // y se vuelve a donde estaba.
          window.__gmRecuperar = function () {
            try {
              window.__gmDeseo = true;
              v.muted = false;
              v.volume = (typeof window.__gmVol === 'number') ? window.__gmVol : 1;
              var donde = v.currentTime || 0;
              if (v.readyState < 2 && donde > 1) {
                var volver = function () {
                  try { v.currentTime = donde; v.play(); } catch (e) {}
                  v.removeEventListener('loadedmetadata', volver);
                };
                v.addEventListener('loadedmetadata', volver);
                try { v.load(); } catch (e) {}
                return;
              }
              if (v.paused && !v.ended) {
                var r = v.play();
                if (r && r.catch) r.catch(function () {});
              }
            } catch (e) {}
          };

          // Anuncios: pulsa "omitir" y, si no hay botón, salta al final del
          // anuncio. El silencio se mantiene solo mientras dura el anuncio y se
          // quita al terminar, para no dejar la canción muda o cortada.
          window.__gmEnAnuncio = false;
          setInterval(function () {
            var enAnuncioAhora = enAnuncio();
            if (!window.__gmEnAnuncio && enAnuncioAhora) {
              window.__gmEnAnuncio = true;
              try { GM.evento('anuncio', 0, 0); } catch (e) {}
            }
            if (window.__gmEnAnuncio && !enAnuncioAhora) {
              window.__gmEnAnuncio = false;
              try { GM.evento('fin-anuncio', 0, 0); } catch (e) {}
              if (window.__gmDeseo) {
                v.muted = false;
                v.volume = (typeof window.__gmVol === 'number') ? window.__gmVol : __VOL__;
                var r = v.play();
                if (r && r.catch) r.catch(function () {});
              }
              return;
            }
            if (!enAnuncioAhora) return;
            var boton = document.querySelector('.ytp-ad-skip-button,.ytp-ad-skip-button-modern,.ytp-skip-ad-button,.ytp-ad-skip-button-container button');
            if (boton) { boton.click(); return; }
            if (isFinite(v.duration) && v.duration - v.currentTime > 1.5) {
              v.muted = true;
              v.currentTime = Math.max(v.duration - 0.25, v.currentTime);
            }
          }, 500);

          // Vigilante: si el sistema, el cambio de visibilidad o el foco de
          // audio pausan el <video>, se vuelve a arrancar mientras el usuario
          // lo haya dejado en reproducción (también en segundo plano).
          setInterval(function () {
            if (!window.__gmDeseo) return;
            if (enAnuncio()) return;
            if (v.paused && !v.ended) {
              v.muted = false;
              v.volume = (typeof window.__gmVol === 'number') ? window.__gmVol : v.volume;
              var r = v.play();
              if (r && r.catch) r.catch(function () {});
            }
          }, 900);

          window.__gm = {
            play: function () {
              window.__gmDeseo = true;
              v.muted = false;
              v.volume = (typeof window.__gmVol === 'number') ? window.__gmVol : __VOL__;
              v.play();
            },
            pause: function () { window.__gmDeseo = false; v.pause(); },
            seek: function (s) { v.currentTime = s; },
            vol: function (x) { window.__gmVol = x; v.volume = x; v.muted = (x <= 0); },
            estado: function () {
              return JSON.stringify({ t: v.currentTime || 0, d: v.duration || 0, p: !v.paused });
            }
          };
          avisar('position');
          return 'ok';
        })();
    """.trimIndent()
}

/**
 * Fachada del motor de audio de GMusic: manda los comandos al motor activo
 * (WebView o, si el vídeo no se puede incrustar, ExoPlayer directo).
 */
object GMusic {

    private enum class Motor { NINGUNO, WEB, DIRECTO }

    @Volatile private var motor = Motor.NINGUNO

    /** Deja listo el respaldo directo (ExoPlayer). La WebView la crea Compose. */
    fun preparar(contexto: Context) {
        GMusicPlayer.attach(contexto.applicationContext)
    }

    /** Carga la canción en la WebView. */
    fun cargarWeb(videoId: String) {
        motor = Motor.WEB
        GMusicPlayer.detener()
        GMusicWeb.cargar(videoId)
    }

    /** Respaldo: reproduce una URL ya resuelta con ExoPlayer. */
    fun cargarDirecto(
        pista: com.zyrovent.glauncher.data.PistaAudio,
        usarCache: Boolean,
        inicioSeg: Int = 0,
        autoPlay: Boolean = true,
        videoId: String? = null
    ) {
        motor = Motor.DIRECTO
        GMusicWeb.detener()
        GMusicPlayer.reproducir(pista, usarCache, inicioSeg, autoPlay, videoId)
    }

    /** ¿El motor activo es el reproductor directo (ExoPlayer)? */
    fun esDirecto(): Boolean = motor == Motor.DIRECTO

    fun pausar() {
        when (motor) {
            Motor.WEB -> GMusicWeb.pausar()
            Motor.DIRECTO -> GMusicPlayer.pausar()
            Motor.NINGUNO -> Unit
        }
    }

    fun reanudar() {
        when (motor) {
            Motor.WEB -> GMusicWeb.reanudar()
            Motor.DIRECTO -> GMusicPlayer.reanudar()
            Motor.NINGUNO -> Unit
        }
    }

    fun detener() {
        when (motor) {
            Motor.WEB -> GMusicWeb.detener()
            Motor.DIRECTO -> GMusicPlayer.detener()
            Motor.NINGUNO -> Unit
        }
        motor = Motor.NINGUNO
    }

    /** URL de audio capturada de la WebView (la más fiable para ExoPlayer). */
    fun pistaCapturada(): com.zyrovent.glauncher.data.PistaAudio? = GMusicWeb.pistaCapturada()

    /** ¿El reproductor ya tiene cargado ese vídeo? Evita recargarlo al volver. */
    fun estaCargado(videoId: String): Boolean = when (motor) {
        Motor.WEB -> GMusicWeb.estaCargado(videoId)
        Motor.DIRECTO -> GMusicPlayer.estaCargado(videoId)
        Motor.NINGUNO -> false
    }

    fun buscar(segundos: Long) {
        when (motor) {
            Motor.WEB -> GMusicWeb.buscar(segundos)
            Motor.DIRECTO -> GMusicPlayer.buscar(segundos)
            Motor.NINGUNO -> Unit
        }
    }

    fun volumen(valor: Float) {
        GMusicWeb.volumen(valor)
        GMusicPlayer.volumen(valor)
    }

    fun isPlaying(): Boolean = when (motor) {
        Motor.WEB -> GMusicWeb.isPlaying()
        Motor.DIRECTO -> GMusicPlayer.isPlaying()
        Motor.NINGUNO -> false
    }

    fun posicionSeg(): Int = when (motor) {
        Motor.WEB -> GMusicWeb.posicionSeg()
        Motor.DIRECTO -> GMusicPlayer.posicionSeg()
        Motor.NINGUNO -> 0
    }
}
