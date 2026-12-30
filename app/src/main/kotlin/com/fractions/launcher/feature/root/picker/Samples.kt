package com.fractions.launcher.feature.root.picker

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import com.fractions.launcher.R
import com.fractions.launcher.core.data.db.NoteEntity
import com.fractions.launcher.core.data.settings.WeatherPlace
import com.fractions.launcher.core.system.MediaPlayer
import com.fractions.launcher.feature.root.CardType
import com.fractions.launcher.feature.root.calculator.CalcState
import com.fractions.launcher.feature.root.calculator.CalculatorCard
import com.fractions.launcher.feature.root.converter.ConverterActions
import com.fractions.launcher.feature.root.converter.ConverterCard
import com.fractions.launcher.feature.root.converter.ConverterChoice
import com.fractions.launcher.feature.root.media.ActivePlayer
import com.fractions.launcher.feature.root.media.MediaActions
import com.fractions.launcher.feature.root.media.MediaCard
import com.fractions.launcher.feature.root.media.MediaState
import com.fractions.launcher.feature.root.notes.NotesActions
import com.fractions.launcher.feature.root.notes.NotesCard
import com.fractions.launcher.feature.root.weather.Sky
import com.fractions.launcher.feature.root.weather.WeatherCard
import com.fractions.launcher.feature.root.weather.WeatherDay
import com.fractions.launcher.feature.root.weather.WeatherMoment
import com.fractions.launcher.feature.root.weather.WeatherReport
import com.fractions.launcher.feature.root.weather.WeatherState
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.PI
import kotlin.math.cos

/** Invented content that shows what our own cards look like before they are added. */
object Samples {
    private const val HOUR = 3600L
    private val today: LocalDate get() = LocalDate.now(ZoneOffset.UTC)

    /** Two in the afternoon, in seconds since 1970. */
    val now: Long get() = today.atStartOfDay().toEpochSecond(ZoneOffset.UTC) + 14 * HOUR

    fun weather(city: String, detailed: Boolean): WeatherState {
        val date = today
        val midnight = date.atStartOfDay().toEpochSecond(ZoneOffset.UTC)
        val hours = List(48) { hour ->
            // Coldest at three in the morning, warmest at three in the afternoon.
            val warmth = 16.0 - 5.5 * cos((hour % 24 - 3) / 12.0 * PI) + hour / 24
            WeatherMoment(midnight + hour * HOUR, warmth, Sky.PARTLY, hour % 24 in 7..20, rainChance = 10, humidity = 58, wind = 12.0)
        }
        val skies = listOf(Sky.PARTLY, Sky.CLEAR, Sky.CLOUDY, Sky.RAIN, Sky.THUNDER, Sky.PARTLY, Sky.CLEAR)
        val chances = listOf(10, 0, 25, 80, 65, 15, 5)
        val days = skies.mapIndexed { i, sky -> WeatherDay(date.plusDays(i.toLong()), 21.5 + i % 3, 10.5 + i % 4, sky, chances[i]) }
        return WeatherState(
            ready = true,
            place = WeatherPlace(city, 0.0, 0.0),
            report = WeatherReport(hours[14], hours, days, offsetSeconds = 0),
            savedAt = now * 1000,
            detailed = detailed,
        )
    }

    fun player(title: String, artist: String, album: String, playing: Boolean = false, position: Long = 0) = MediaPlayer(
        id = title, packageName = "", title = title, artist = artist, album = album, artwork = null, playing = playing,
        duration = 214_000, position = position, positionTime = SystemClock.elapsedRealtime(), speed = 1f, canSeek = true,
    )

    fun notes(vararg texts: Pair<String, String>): List<NoteEntity> = texts.mapIndexed { i, (title, content) ->
        val time = (now - i * 26 * HOUR) * 1000
        NoteEntity(id = i + 1L, title = title, content = content, createdAt = time, updatedAt = time)
    }
}

/** The content of one of our own cards, filled with sample data. */
@Composable
internal fun OwnPreview(type: CardType) {
    when (type) {
        CardType.WEATHER -> {
            val city = stringResource(R.string.root_sample_city)
            WeatherCard(remember(city) { Samples.weather(city, detailed = false) }, Samples.now, null, {}, {}, {})
        }
        CardType.CALCULATOR -> CalculatorCard(CalcState("128÷4", "32", finished = true)) {}
        CardType.MEDIA -> {
            val title = stringResource(R.string.root_sample_track)
            val artist = stringResource(R.string.root_sample_artist)
            val album = stringResource(R.string.root_sample_album)
            val state = remember(title, artist, album) { MediaState.Active(listOf(ActivePlayer(Samples.player(title, artist, album), null))) }
            MediaCard(state, null, remember { MediaActions() })
        }
        CardType.CONVERTER -> ConverterCard(remember { ConverterChoice() }, remember { ConverterActions() })
        CardType.NOTES -> {
            val first = stringResource(R.string.root_sample_note_1) to stringResource(R.string.root_sample_note_1_text)
            val second = stringResource(R.string.root_sample_note_2) to stringResource(R.string.root_sample_note_2_text)
            NotesCard(remember(first, second) { Samples.notes(first, second) }, null, null, active = false, remember { NotesActions() })
        }
        CardType.HOSTED -> Unit
    }
}
