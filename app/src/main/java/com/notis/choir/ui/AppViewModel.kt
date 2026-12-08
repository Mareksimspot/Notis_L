package com.notis.choir.ui

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.notis.choir.ConcertMode
import com.notis.choir.audio.PianoSynth
import com.notis.choir.data.Concert
import com.notis.choir.data.ImportResult
import com.notis.choir.data.Importer
import com.notis.choir.data.Library
import com.notis.choir.data.Song
import kotlinx.coroutines.launch
import java.io.File

sealed interface Screen {
    data object Concerts : Screen
    data class Songs(val concert: Concert) : Screen
    data class Viewer(val concert: Concert, val songIndex: Int) : Screen
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val library = Library(File(app.filesDir, "concerts"))
    private val importer = Importer(app.contentResolver, library)
    val piano = PianoSynth()
    private val concertMode = ConcertMode(app)

    var concertModeOn by mutableStateOf(concertMode.isOn)
        private set
    /** The user went to Settings to allow Do Not Disturb access; turn concert mode on when they return. */
    var concertModeWaitingForAccess by mutableStateOf(false)
    val concertModeAllowed get() = concertMode.isAllowed

    var screen by mutableStateOf<Screen>(Screen.Concerts)
        private set
    var concerts by mutableStateOf(library.concerts())
        private set
    var songs by mutableStateOf<List<Song>>(emptyList())
        private set

    /** Files shared from another app, waiting for the user to pick a concert. */
    var pendingShare by mutableStateOf<List<Uri>>(emptyList())
        private set
    var message by mutableStateOf<String?>(null)
    var importing by mutableStateOf(false)
        private set

    private var notesCache: Pair<File, SongNotes>? = null

    fun notesFor(song: Song): SongNotes {
        notesCache?.let { (file, notes) -> if (file == song.file) return notes }
        return SongNotes(library.notesFile(song), viewModelScope).also { notesCache = song.file to it }
    }

    fun setConcertMode(on: Boolean) {
        if (on) concertMode.turnOn() else concertMode.turnOff()
        concertModeOn = concertMode.isOn
    }

    /** Re-reads the state on return to the app, since Do Not Disturb can change from Quick Settings. */
    fun refreshConcertMode() {
        if (concertModeWaitingForAccess && concertMode.isAllowed) {
            concertModeWaitingForAccess = false
            concertMode.turnOn()
        }
        concertModeOn = concertMode.isOn
    }

    fun openConcert(concert: Concert) {
        songs = library.songs(concert)
        screen = Screen.Songs(library.concert(concert.dir))
    }

    fun openSong(concert: Concert, index: Int) {
        songs = library.songs(concert)
        if (songs.isNotEmpty()) screen = Screen.Viewer(concert, index.coerceIn(0, songs.lastIndex))
    }

    fun back() {
        when (val s = screen) {
            is Screen.Viewer -> openConcert(s.concert)
            is Screen.Songs -> {
                concerts = library.concerts()
                screen = Screen.Concerts
            }
            Screen.Concerts -> Unit
        }
    }

    fun createConcert(name: String): Concert = library.createConcert(name).also { concerts = library.concerts() }

    fun renameConcert(concert: Concert, name: String) {
        library.renameConcert(concert, name)
        concerts = library.concerts()
    }

    fun deleteConcert(concert: Concert) {
        library.deleteConcert(concert)
        concerts = library.concerts()
    }

    fun renameSong(concert: Concert, song: Song, name: String) {
        library.renameSong(concert, song, name)
        refreshSongs(concert)
    }

    fun deleteSong(concert: Concert, song: Song) {
        library.deleteSong(concert, song)
        refreshSongs(concert)
    }

    fun moveSong(concert: Concert, song: Song, delta: Int) {
        library.moveSong(concert, song, delta)
        refreshSongs(concert)
    }

    fun import(concert: Concert, uris: List<Uri>, name: String? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importing = true
            val result = importer.import(concert, uris, name)
            importing = false
            message = describe(result)
            openConcert(concert)
        }
    }

    fun receiveShare(uris: List<Uri>) {
        if (uris.isNotEmpty()) pendingShare = uris
    }

    fun finishShare(concert: Concert?) {
        val uris = pendingShare
        pendingShare = emptyList()
        if (concert != null) import(concert, uris)
    }

    private fun refreshSongs(concert: Concert) {
        songs = library.songs(concert)
        screen = Screen.Songs(library.concert(concert.dir))
    }

    private fun describe(result: ImportResult): String = buildString {
        if (result.added.isNotEmpty()) append("Added ${result.added.joinToString { it.name }}.")
        if (result.failed.isNotEmpty()) {
            if (isNotEmpty()) append(" ")
            append("Could not open ${result.failed.joinToString()} as sheet music.")
        }
    }

    override fun onCleared() {
        piano.release()
    }
}
