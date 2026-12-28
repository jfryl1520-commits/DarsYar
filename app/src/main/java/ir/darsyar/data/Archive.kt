package ir.darsyar.data

import android.content.Context
import android.net.Uri
import ir.darsyar.domain.*
import java.io.*
import java.util.UUID
import java.util.zip.*
import org.json.*

/** A portable library. Only generated file names are used on the receiving device. */
internal object Archive {
    data class Snapshot(val library: List<Pair<Book, List<Entry>>>, val files: Collection<File>)

    fun write(ctx: Context, uri: Uri, books: List<ShelfBook>, items: List<Record>) {
        val media = linkedMapOf<String, String>()
        fun file(path: String) =
            if (path.isBlank()) "" else media.getOrPut(path) { "asset-${media.size}" }
        val groups = items.groupBy { it.bookId }
        val data = JSONArray()
        for (row in books.sortedBy { it.id }) {
            val b = row.book
            val obj =
                JSONObject()
                    .put("key", b.transferId)
                    .put("web", b.websiteId)
                    .put("name", b.name)
                    .put("subject", b.subject)
                    .put("color", b.color)
                    .put("cover", file(b.image))
                    .put("total", b.total)
                    .put("page", b.page)
                    .put("chapters", Chapters().encode(b.chapters))
                    .put("pinned", b.pinned)
                    .put("exam", b.exam)
                    .put("examMinute", b.examMinute)
                    .put("highest", b.highest)
                    .put("finished", b.finished)
            val records = JSONArray()
            for (r in groups[row.id].orEmpty().sortedBy { it.id }) {
                val e = r.entry
                records.put(
                    JSONObject()
                        .put("kind", e.kind.name)
                        .put("front", e.front)
                        .put("back", e.back)
                        .put("page", e.page)
                        .put("chapter", e.chapter)
                        .put("tag", e.tag)
                        .put("color", e.color)
                        .put("image", file(e.image))
                        .put("audio", file(e.audio))
                        .put("pdf", file(e.pdf.orEmpty()))
                        .put("pinned", e.pinned)
                        .put("difficulty", e.difficulty)
                        .put("status", e.status)
                        .put("answered", e.answered)
                        .put("due", e.due)
                        .put("interval", e.interval)
                        .put("reviewed", e.reviewed)
                )
            }
            data.put(obj.put("records", records))
        }
        val manifest = JSONObject().put("darsyar", 1).put("library", data).toString().toByteArray()
        require(manifest.size <= 32 * 1024 * 1024)
        ZipOutputStream(requireNotNull(ctx.contentResolver.openOutputStream(uri)).buffered()).use {
            zip ->
            zip.putNextEntry(ZipEntry("library.json"))
            zip.write(manifest)
            zip.closeEntry()
            for ((path, name) in media) {
                zip.putNextEntry(ZipEntry(name))
                File(path).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    private fun copy(input: InputStream, out: OutputStream, limit: Long): Long {
        var bytes = 0L
        val buf = ByteArray(32768)
        while (true) {
            val count = input.read(buf)
            if (count < 0) return bytes
            bytes += count
            require(bytes <= limit)
            out.write(buf, 0, count)
        }
    }

    fun read(ctx: Context, uri: Uri): Snapshot {
        val dir = File(ctx.filesDir, "media").apply { mkdirs() }
        val files = mutableMapOf<String, File>()
        try {
            ZipInputStream(requireNotNull(ctx.contentResolver.openInputStream(uri)).buffered())
                .use { zip ->
                    require(zip.nextEntry?.name == "library.json")
                    val bytes = ByteArrayOutputStream()
                    copy(zip, bytes, 32L * 1024 * 1024)
                    val root = JSONObject(bytes.toString("UTF-8"))
                    require(root.getInt("darsyar") == 1)
                    var available = dir.usableSpace - 64L * 1024 * 1024
                    while (true) {
                        val key = zip.nextEntry?.name ?: break
                        require(key == "asset-${files.size}" && files.size < 100000)
                        val target = File(dir, UUID.randomUUID().toString() + ".bin")
                        files[key] = target
                        available -= target.outputStream().use { copy(zip, it, available) }
                    }
                    fun path(key: String): String =
                        if (key.isEmpty()) "" else files.getValue(key).absolutePath
                    val books = root.getJSONArray("library")
                    val rows =
                        List(books.length()) { i ->
                            val o = books.getJSONObject(i)
                            val b =
                                Book(
                                    name = o.getString("name"),
                                    subject = o.getInt("subject"),
                                    color = o.getInt("color"),
                                    image = path(o.getString("cover")),
                                    total = o.getInt("total"),
                                    page = o.getInt("page"),
                                    chapters = Chapters().decode(o.getString("chapters")),
                                    pinned = o.getBoolean("pinned"),
                                    exam = if (o.has("exam")) o.getLong("exam") else null,
                                    examMinute =
                                        if (o.isNull("examMinute")) null
                                        else o.getInt("examMinute"),
                                    highest = o.getInt("highest"),
                                    finished = o.getBoolean("finished"),
                                    websiteId = o.getString("web"),
                                    transferId = o.getString("key"),
                                )
                            require(
                                b.name.isNotBlank() &&
                                    b.transferId.isNotBlank() &&
                                    b.subject in -1..13 &&
                                    b.color in -1..12
                            )
                            require(b.page in 0..b.total && b.highest >= b.page)
                            b.examMinute?.let { require(b.exam != null && it in 0..1439) }
                            b.exam?.let {
                                require(java.time.LocalDate.ofEpochDay(it).year in 1..9999)
                            }
                            val entries = o.getJSONArray("records")
                            val records =
                                List(entries.length()) { j ->
                                    val x = entries.getJSONObject(j)
                                    val e =
                                        Entry(
                                            kind = Kind.valueOf(x.getString("kind")),
                                            front = x.getString("front"),
                                            back = x.getString("back"),
                                            page = x.getString("page"),
                                            chapter = x.getString("chapter"),
                                            tag = x.getString("tag"),
                                            color = x.getInt("color"),
                                            image = path(x.getString("image")),
                                            audio = path(x.getString("audio")),
                                            pdf = path(x.optString("pdf")).ifEmpty { null },
                                            pinned = x.getBoolean("pinned"),
                                            difficulty = x.getInt("difficulty"),
                                            status = x.getInt("status"),
                                            answered = x.getBoolean("answered"),
                                            due = x.getLong("due"),
                                            interval = x.getInt("interval"),
                                            reviewed = x.getInt("reviewed"),
                                        )
                                    require(
                                        e.front.isNotBlank() &&
                                            e.status in 0..2 &&
                                            e.color in 0..5 &&
                                            e.difficulty in 0..2 &&
                                            e.interval in 0..90
                                    )
                                    e
                                }
                            b to records
                        }
                    return Snapshot(rows, files.values)
                }
        } catch (e: Exception) {
            files.values.forEach { it.delete() }
            throw e
        }
    }
}
