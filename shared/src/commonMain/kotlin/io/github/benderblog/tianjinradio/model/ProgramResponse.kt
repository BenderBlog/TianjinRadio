package io.github.benderblog.tianjinradio.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ProgramResponse(
    val code: Int = 0,
    val message: String = "",
    val timestamp: Long = 0,
    @SerialName("programslist") val programsList: ProgramsList? = null,
)

@Serializable
data class ProgramsList(
    val channelId: String,
    val data: List<ProgramDay>,
)

@Serializable
data class ProgramDay(
    val channelId: String,
    val systemDate: String,
    val programs: List<Program>,
)

@Serializable
data class Program(
    val id: String,
    val text: String,
    val control: Int,
    val channelId: String,
    val startTime: String,
    val endTime: String,
    val systemDate: String,
)
