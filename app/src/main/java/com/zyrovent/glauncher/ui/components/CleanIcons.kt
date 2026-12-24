package com.zyrovent.glauncher.ui.components

import androidx.annotation.DrawableRes
import com.zyrovent.glauncher.R

/**
 * Equivalentes limpios (Font Awesome Free, convertidos a vector) de los iconos
 * pixel-art de Bedrock. En Material You 3 se usan estos para que la interfaz no
 * se vea pixelada; en Bedrock se sigue dibujando el icono de siempre.
 */
@DrawableRes
fun cleanIconFor(art: PixelArt): Int? = CleanIcons[art]

private val CleanIcons: Map<PixelArt, Int> by lazy {
    mapOf(
        IconHome to R.drawable.ic_home,
        IconList to R.drawable.ic_list,
        IconHead to R.drawable.ic_user,
        IconChat to R.drawable.ic_chat,
        IconSend to R.drawable.ic_send,
        IconNote to R.drawable.ic_music,
        IconBlock to R.drawable.ic_block,
        IconGear to R.drawable.ic_gear,
        IconPlay to R.drawable.ic_play,
        IconPause to R.drawable.ic_pause,
        IconStop to R.drawable.ic_stop,
        IconDownload to R.drawable.ic_download,
        IconBack to R.drawable.ic_arrow_left,
        IconSearch to R.drawable.ic_search,
        IconStar to R.drawable.ic_star,
        IconFolder to R.drawable.ic_folder,
        IconClose to R.drawable.ic_close,
        IconCheck to R.drawable.ic_check,
        IconBell to R.drawable.ic_bell,
        IconVolume to R.drawable.ic_volume,
        IconPlaylistQueue to R.drawable.ic_queue,
        IconArrowLeft to R.drawable.ic_arrow_left,
        IconArrowRight to R.drawable.ic_arrow_right,
        IconCart to R.drawable.ic_cart,
        IconBrush to R.drawable.ic_brush,
        IconGamepad to R.drawable.ic_gamepad,
        IconJava to R.drawable.ic_java,
        IconWorld to R.drawable.ic_world,
        IconTrash to R.drawable.ic_trash,
        IconMenu to R.drawable.ic_menu,
        IconGif to R.drawable.ic_film,
        IconReply to R.drawable.ic_reply,
        IconDisk to R.drawable.ic_disk,
        IconPhone to R.drawable.ic_phone,
        IconMic to R.drawable.ic_mic,
        IconSpeaker to R.drawable.ic_speaker,
        IconClock to R.drawable.ic_clock
    )
}
