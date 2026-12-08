package com.notis.choir.data

import java.io.File
import java.io.OutputStream

data class Concert(val name: String, val dir: File, val songCount: Int)

data class Song(val name: String, val file: File)

/**
 * Concerts are folders under [root]; songs are the PDF files inside them.
 * Each concert keeps its song order in `.order` and stylus notes in `.notes/<file>.json`.
 */
class Library(private val root: File) {

    init {
        root.mkdirs()
    }

    fun concerts(): List<Concert> =
        root.listFiles { f -> f.isDirectory }.orEmpty()
            .sortedBy { it.name.lowercase() }
            .map { Concert(it.name, it, pdfFiles(it).size) }

    fun concert(dir: File): Concert = Concert(dir.name, dir, pdfFiles(dir).size)

    fun createConcert(name: String): Concert {
        val dir = uniqueFile(root, sanitize(name), "")
        dir.mkdirs()
        return concert(dir)
    }

    fun renameConcert(concert: Concert, newName: String): Concert {
        val clean = sanitize(newName)
        if (clean == concert.name) return concert
        val target = uniqueFile(root, clean, "")
        check(concert.dir.renameTo(target)) { "Could not rename ${concert.name}" }
        return concert(target)
    }

    fun deleteConcert(concert: Concert) {
        concert.dir.deleteRecursively()
    }

    fun songs(concert: Concert): List<Song> {
        val files = pdfFiles(concert.dir).associateBy { it.name }
        val ordered = readOrder(concert.dir).mapNotNull { files[it] }
        val rest = files.values.filter { it !in ordered }.sortedBy { it.name.lowercase() }
        return (ordered + rest).map { Song(it.nameWithoutExtension, it) }
    }

    /** Adds a song at the end of the concert; [write] fills in the PDF bytes. */
    fun addSong(concert: Concert, name: String, write: (OutputStream) -> Unit): Song {
        val target = uniqueFile(concert.dir, sanitize(name.removeSuffix(".pdf").removeSuffix(".PDF")), ".pdf")
        val temp = File(concert.dir, ".${target.name}.part")
        try {
            temp.outputStream().use(write)
            check(temp.renameTo(target)) { "Could not save ${target.name}" }
        } finally {
            temp.delete()
        }
        writeOrder(concert.dir, songs(concert).map { it.file.name }.filter { it != target.name } + target.name)
        return Song(target.nameWithoutExtension, target)
    }

    fun renameSong(concert: Concert, song: Song, newName: String): Song {
        val clean = sanitize(newName)
        if (clean == song.name) return song
        val order = songs(concert).map { it.file.name }
        val target = uniqueFile(concert.dir, clean, ".pdf")
        check(song.file.renameTo(target)) { "Could not rename ${song.name}" }
        notesFile(song).let { if (it.exists()) it.renameTo(notesFile(Song(clean, target))) }
        writeOrder(concert.dir, order.map { if (it == song.file.name) target.name else it })
        return Song(target.nameWithoutExtension, target)
    }

    fun deleteSong(concert: Concert, song: Song) {
        val order = songs(concert).map { it.file.name }
        song.file.delete()
        notesFile(song).delete()
        writeOrder(concert.dir, order - song.file.name)
    }

    /** Moves a song up (negative [delta]) or down in the concert program. */
    fun moveSong(concert: Concert, song: Song, delta: Int) {
        val order = songs(concert).map { it.file.name }.toMutableList()
        val from = order.indexOf(song.file.name)
        if (from < 0) return
        val to = (from + delta).coerceIn(0, order.lastIndex)
        order.add(to, order.removeAt(from))
        writeOrder(concert.dir, order)
    }

    fun notesFile(song: Song): File = File(song.file.parentFile, ".notes/${song.file.name}.json")

    private fun pdfFiles(dir: File): List<File> =
        dir.listFiles { f -> f.isFile && f.extension.equals("pdf", ignoreCase = true) && !f.name.startsWith(".") }
            .orEmpty().toList()

    private fun readOrder(dir: File): List<String> =
        File(dir, ORDER_FILE).takeIf { it.exists() }?.readLines()?.filter { it.isNotBlank() }.orEmpty()

    private fun writeOrder(dir: File, names: List<String>) {
        File(dir, ORDER_FILE).writeText(names.joinToString("\n"))
    }

    companion object {
        private const val ORDER_FILE = ".order"

        fun sanitize(name: String): String =
            name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
                .trim()
                .trimStart('.')
                .take(80)
                .trim()
                .ifEmpty { "Untitled" }

        /** Returns `dir/base+ext`, or `dir/base (2)+ext` and so on when that name is taken. */
        fun uniqueFile(dir: File, base: String, ext: String): File {
            var file = File(dir, base + ext)
            var n = 2
            while (file.exists()) file = File(dir, "$base ($n)$ext").also { n++ }
            return file
        }
    }
}
