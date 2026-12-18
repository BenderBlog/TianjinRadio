package io.github.benderblog.tianjinradio.model

import kotlin.collections.listOf

enum class ChannelType { RADIO, TV }

data class RadioStation(
    val name: String,
    val channelId: String,
    val iconUrl: String,
    val nameKey: String? = null,
    val type: ChannelType = ChannelType.RADIO,
)

val tianjinTvStations = listOf(
    RadioStation("天津卫视", "30001110000000000000000000000698", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/1069/OfHIHHnTFSsmAikGwseXnZaxxCvXqUv1944.jpg", type = ChannelType.TV),
    RadioStation("天津新闻", "30001110000000000000000000000699", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0410/WvuEgggwHhWXiGlfnKoTgtVFHMpVySd5253.jpg", type = ChannelType.TV),
    RadioStation("天津文艺", "30001110000000000000000000000700", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0410/vByNddWwTgIGaVocsVmWWuCXXiwFBrR5260.jpg", type = ChannelType.TV),
    RadioStation("天津影视", "30001110000000000000000000000701", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0410/BTshVVIHWWZVQCmUuSivILNOKhwORvI5270.jpg", type = ChannelType.TV),
    RadioStation("天津都市", "30001110000000000000000000000702", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0410/TxPcssZTvIKCjNirynaBZhlfZVHirtV5274.jpg", type = ChannelType.TV),
    RadioStation("天津体育", "30001110000000000000000000000692", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0410/WvuEgggwHhWXiGlfnKoTgtVFHMpVyUm5276.jpg", type = ChannelType.TV),
    RadioStation("天津教育", "30001110000000000000000000000693", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0573/loUWffvGCWBMhbtefFuNvwYQdrUHbFt3564.png", type = ChannelType.TV),
    RadioStation("三佳购物", "30001110000000000000000000000697", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0410/TxPcssZTvIKCjNirynaBZhlfZVHirvY5290.jpg", type = ChannelType.TV),
    RadioStation("天津卫视 4K", "30001110000000000000000000002842", "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/1069/OfHIHHnTFSsmAikGwseXnZaxxCvXqUv1944.jpg", type = ChannelType.TV),
)

fun stationsFor(type: ChannelType): List<RadioStation> = when (type) {
    ChannelType.RADIO -> tianjinRadioStations
    ChannelType.TV -> tianjinTvStations
}

val tianjinRadioStations = listOf(
    RadioStation(
        "天津相声广播",
        "30001110000000000000000000000691",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/TxPcssZTvIKCjNirynaBZhlfYjUeSLU1146.png",
        nameKey = "station_xiangsheng",
    ),
    RadioStation(
        "天津新闻广播",
        "30001110000000000000000000000684",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/nsLRvvdZVJUTrxfwtYcSdeFPEIwDbLL1136.png",
        nameKey = "station_news",
    ),
    RadioStation(
        "天津交通广播",
        "30001110000000000000000000000686",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/jkVTNNOmaXfuVLIMXrZQOThJwsUAasB1141.png",
        nameKey = "station_traffic",
    ),
    RadioStation(
        "天津经济广播",
        "30001110000000000000000000000682",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/AJoLSSrjeUyWuISRNGnYrOZbjEEvUSp1121.png",
        nameKey = "station_economy",
    ),
    RadioStation(
        "天津生活广播",
        "30001110000000000000000000000685",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/pwKUUURusEtcCUXTIhGPRMrWiqBbBvA1138.png",
        nameKey = "station_life",
    ),
    RadioStation(
        "天津文艺广播",
        "30001110000000000000000000000683",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0708/IZYHzzkLgjeHXTTyMJxWkiWnCmklLwY5748.png",
        nameKey = "station_entertainment",
    ),
    RadioStation(
        "天津音乐广播",
        "30001110000000000000000000000689",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0530/dUiYttDeAyXZsKsuoCuJDcVENwSTvcQ0862.jpg",
        nameKey = "station_music",
    ),
    RadioStation(
        "天津小说广播",
        "30001110000000000000000000000687",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/UrvBOOyXfusQUjANTwJcySkGdgCuJJZ1142.png",
        nameKey = "station_novel",
    ),
    RadioStation(
        "私家车音乐广播",
        "30001110000000000000000000000688",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0523/WIbuvvjuhQkwFHBuUATgjmTSxuLWDsV0752.jpg",
        nameKey = "station_driving",
    ),
    RadioStation(
        "经典音乐广播",
        "30001110000000000000000000001083",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0530/DXxknnpcrPweYYUmBTMypuANprJhlpq0863.jpg",
        nameKey = "station_classical",
    ),
    RadioStation(
        "现网听新闻广播",
        "30001110000000000000000000000690",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0350/QjGDTTXoiFOtKuWUDUIaXBLAUXdzImC1119.png",
        nameKey = "station_tv_news",
    ),
    RadioStation(
        "京津冀之声",
        "30001110000000000000000000002746",
        "https://s1.wisetv.com.cn/pic/1000/4110/0000/0000/0000/0000/0404/XGFajjwUypwYEAMiTWbDwyJliPBYesA9603.png",
        nameKey = "station_beijing_tianjin_hebei",
    ),
)
