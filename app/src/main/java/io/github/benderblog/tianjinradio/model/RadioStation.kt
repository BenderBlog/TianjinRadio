package io.github.benderblog.tianjinradio.model

import androidx.annotation.StringRes
import io.github.benderblog.tianjinradio.R
import kotlin.collections.listOf

data class RadioStation(
    val name: String,
    val channelId: String,
    val iconUrl: String,
    @StringRes val nameResId: Int = 0,
)

val tianjinRadioStations = listOf(
    RadioStation(
        "天津相声广播",
        "30001110000000000000000000000691",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/TxPcssZTvIKCjNirynaBZhlfYjUeSLU1146.png",
        nameResId = R.string.station_xiangsheng,
    ),
    RadioStation(
        "天津新闻广播",
        "30001110000000000000000000000684",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/nsLRvvdZVJUTrxfwtYcSdeFPEIwDbLL1136.png",
        nameResId = R.string.station_news,
    ),
    RadioStation(
        "天津交通广播",
        "30001110000000000000000000000686",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/jkVTNNOmaXfuVLIMXrZQOThJwsUAasB1141.png",
        nameResId = R.string.station_traffic,
    ),
    RadioStation(
        "天津经济广播",
        "30001110000000000000000000000682",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/AJoLSSrjeUyWuISRNGnYrOZbjEEvUSp1121.png",
        nameResId = R.string.station_economy,
    ),
    RadioStation(
        "天津生活广播",
        "30001110000000000000000000000685",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/pwKUUURusEtcCUXTIhGPRMrWiqBbBvA1138.png",
        nameResId = R.string.station_life,
    ),
    RadioStation(
        "天津文艺广播",
        "30001110000000000000000000000683",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0708/IZYHzzkLgjeHXTTyMJxWkiWnCmklLwY5748.png",
        nameResId = R.string.station_entertainment,
    ),
    RadioStation(
        "天津音乐广播",
        "30001110000000000000000000000689",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0530/dUiYttDeAyXZsKsuoCuJDcVENwSTvcQ0862.jpg",
        nameResId = R.string.station_music,
    ),
    RadioStation(
        "天津小说广播",
        "30001110000000000000000000000687",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/UrvBOOyXfusQUjANTwJcySkGdgCuJJZ1142.png",
        nameResId = R.string.station_novel,
    ),
    RadioStation(
        "私家车音乐广播",
        "30001110000000000000000000000688",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0523/WIbuvvjuhQkwFHBuUATgjmTSxuLWDsV0752.jpg",
        nameResId = R.string.station_driving,
    ),
    RadioStation(
        "经典音乐广播",
        "30001110000000000000000000001083",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0530/DXxknnpcrPweYYUmBTMypuANprJhlpq0863.jpg",
        nameResId = R.string.station_classical,
    ),
    RadioStation(
        "现网听新闻广播",
        "30001110000000000000000000000690",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/QjGDTTXoiFOtKuWUDUIaXBLAUXdzImC1119.png",
        nameResId = R.string.station_tv_news,
    ),
    RadioStation(
        "京津冀之声",
        "30001110000000000000000000002746",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0404/XGFajjwUypwYEAMiTWbDwyJliPBYesA9603.png",
        nameResId = R.string.station_beijing_tianjin_hebei,
    ),
)
