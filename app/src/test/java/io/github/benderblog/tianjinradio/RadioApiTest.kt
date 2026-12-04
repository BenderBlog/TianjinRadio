package io.github.benderblog.tianjinradio

import io.github.benderblog.tianjinradio.model.tianjinRadioStations
import io.github.benderblog.tianjinradio.repository.RadioApi
import org.junit.Test
import org.junit.Assert.*
import kotlinx.coroutines.runBlocking

class RadioApiTest {

    @Test
    fun fetchPlayApiOk() {
        val api = RadioApi()
        val failures = mutableListOf<String>()

        for (station in tianjinRadioStations) {
            runBlocking {
                api.fetchPlayUrl(station)
                    .onSuccess { url ->
                        if (url.isBlank()) {
                            failures.add("${station.name}: Empty Play URL")
                        } else {
                            println("${station.name}: $url")
                        }
                    }
                    .onFailure { error ->
                        failures.add("${station.name}: $error")
                    }
            }
        }

        assertTrue(
            "Following station failed：\n${failures.joinToString("\n")}",
            failures.isEmpty(),
        )

    }
}