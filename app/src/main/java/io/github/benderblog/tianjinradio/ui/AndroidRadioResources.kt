package io.github.benderblog.tianjinradio.ui

import io.github.benderblog.tianjinradio.R

private val textIds = mapOf(
    "app_name" to R.string.app_name,
    "screen_title" to R.string.screen_title,
    "current_program" to R.string.current_program,
    "about_title" to R.string.about_title,
    "about_description" to R.string.about_description,
    "confirm" to R.string.confirm,
    "view_on_github" to R.string.view_on_github,
    "select_station" to R.string.select_station,
    "network_disconnected" to R.string.network_disconnected,
    "network_disconnected_resume" to R.string.network_disconnected_resume,
    "network_unavailable_resume" to R.string.network_unavailable_resume,
    "fetching_play_url" to R.string.fetching_play_url,
    "buffering" to R.string.buffering,
    "playback_failed" to R.string.playback_failed,
    "fetch_play_url_failed" to R.string.fetch_play_url_failed,
    "playback_start_timeout" to R.string.playback_start_timeout,
    "connection_failed" to R.string.connection_failed,
    "previous_station" to R.string.previous_station,
    "next_station" to R.string.next_station,
    "play" to R.string.play,
    "pause" to R.string.pause,
    "station_xiangsheng" to R.string.station_xiangsheng,
    "station_news" to R.string.station_news,
    "station_traffic" to R.string.station_traffic,
    "station_economy" to R.string.station_economy,
    "station_life" to R.string.station_life,
    "station_entertainment" to R.string.station_entertainment,
    "station_music" to R.string.station_music,
    "station_novel" to R.string.station_novel,
    "station_driving" to R.string.station_driving,
    "station_classical" to R.string.station_classical,
    "station_tv_news" to R.string.station_tv_news,
    "station_beijing_tianjin_hebei" to R.string.station_beijing_tianjin_hebei,
)

fun radioTextId(key: String): Int = requireNotNull(textIds[key])

fun radioTextKey(id: Int): String = textIds.entries.firstOrNull { it.value == id }?.key ?: "playback_failed"

