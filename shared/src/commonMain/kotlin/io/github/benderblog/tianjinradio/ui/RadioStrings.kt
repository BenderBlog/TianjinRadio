package io.github.benderblog.tianjinradio.ui

import androidx.compose.runtime.Composable
import io.github.benderblog.tianjinradio.resources.Res
import io.github.benderblog.tianjinradio.resources.app_name
import io.github.benderblog.tianjinradio.resources.screen_title
import io.github.benderblog.tianjinradio.resources.radio
import io.github.benderblog.tianjinradio.resources.television
import io.github.benderblog.tianjinradio.resources.fullscreen
import io.github.benderblog.tianjinradio.resources.exit_fullscreen
import io.github.benderblog.tianjinradio.resources.current_program
import io.github.benderblog.tianjinradio.resources.about_title
import io.github.benderblog.tianjinradio.resources.about_description
import io.github.benderblog.tianjinradio.resources.confirm
import io.github.benderblog.tianjinradio.resources.view_on_github
import io.github.benderblog.tianjinradio.resources.select_station
import io.github.benderblog.tianjinradio.resources.network_disconnected
import io.github.benderblog.tianjinradio.resources.network_disconnected_resume
import io.github.benderblog.tianjinradio.resources.network_unavailable_resume
import io.github.benderblog.tianjinradio.resources.fetching_play_url
import io.github.benderblog.tianjinradio.resources.buffering
import io.github.benderblog.tianjinradio.resources.playback_failed
import io.github.benderblog.tianjinradio.resources.fetch_play_url_failed
import io.github.benderblog.tianjinradio.resources.playback_start_timeout
import io.github.benderblog.tianjinradio.resources.connection_failed
import io.github.benderblog.tianjinradio.resources.previous_station
import io.github.benderblog.tianjinradio.resources.next_station
import io.github.benderblog.tianjinradio.resources.play
import io.github.benderblog.tianjinradio.resources.pause
import io.github.benderblog.tianjinradio.resources.speech_enable
import io.github.benderblog.tianjinradio.resources.speech_disable
import io.github.benderblog.tianjinradio.resources.speech_downloading
import io.github.benderblog.tianjinradio.resources.speech_error
import io.github.benderblog.tianjinradio.resources.speech_listening
import io.github.benderblog.tianjinradio.resources.speech_paused
import io.github.benderblog.tianjinradio.resources.station_xiangsheng
import io.github.benderblog.tianjinradio.resources.station_news
import io.github.benderblog.tianjinradio.resources.station_traffic
import io.github.benderblog.tianjinradio.resources.station_economy
import io.github.benderblog.tianjinradio.resources.station_life
import io.github.benderblog.tianjinradio.resources.station_entertainment
import io.github.benderblog.tianjinradio.resources.station_music
import io.github.benderblog.tianjinradio.resources.station_novel
import io.github.benderblog.tianjinradio.resources.station_driving
import io.github.benderblog.tianjinradio.resources.station_classical
import io.github.benderblog.tianjinradio.resources.station_tv_news
import io.github.benderblog.tianjinradio.resources.station_beijing_tianjin_hebei
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun radioText(key: String, vararg args: Any): String {
    val resource = when (key) {
        "app_name" -> Res.string.app_name
        "screen_title" -> Res.string.screen_title
        "radio" -> Res.string.radio
        "television" -> Res.string.television
        "fullscreen" -> Res.string.fullscreen
        "exit_fullscreen" -> Res.string.exit_fullscreen
        "current_program" -> Res.string.current_program
        "about_title" -> Res.string.about_title
        "about_description" -> Res.string.about_description
        "confirm" -> Res.string.confirm
        "view_on_github" -> Res.string.view_on_github
        "select_station" -> Res.string.select_station
        "network_disconnected" -> Res.string.network_disconnected
        "network_disconnected_resume" -> Res.string.network_disconnected_resume
        "network_unavailable_resume" -> Res.string.network_unavailable_resume
        "fetching_play_url" -> Res.string.fetching_play_url
        "buffering" -> Res.string.buffering
        "playback_failed" -> Res.string.playback_failed
        "fetch_play_url_failed" -> Res.string.fetch_play_url_failed
        "playback_start_timeout" -> Res.string.playback_start_timeout
        "connection_failed" -> Res.string.connection_failed
        "previous_station" -> Res.string.previous_station
        "next_station" -> Res.string.next_station
        "play" -> Res.string.play
        "pause" -> Res.string.pause
        "speech_enable" -> Res.string.speech_enable
        "speech_disable" -> Res.string.speech_disable
        "speech_downloading" -> Res.string.speech_downloading
        "speech_error" -> Res.string.speech_error
        "speech_listening" -> Res.string.speech_listening
        "speech_paused" -> Res.string.speech_paused
        "station_xiangsheng" -> Res.string.station_xiangsheng
        "station_news" -> Res.string.station_news
        "station_traffic" -> Res.string.station_traffic
        "station_economy" -> Res.string.station_economy
        "station_life" -> Res.string.station_life
        "station_entertainment" -> Res.string.station_entertainment
        "station_music" -> Res.string.station_music
        "station_novel" -> Res.string.station_novel
        "station_driving" -> Res.string.station_driving
        "station_classical" -> Res.string.station_classical
        "station_tv_news" -> Res.string.station_tv_news
        "station_beijing_tianjin_hebei" -> Res.string.station_beijing_tianjin_hebei
        else -> error("Unknown string: $key")
    }
    return stringResource(resource, *args)
}
