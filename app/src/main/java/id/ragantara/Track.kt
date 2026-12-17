package id.ragantara

import android.location.Location
import java.io.File

data class Point(val time: Long, val lat: Double, val lng: Double, val accuracy: Float, val segment: Int)
data class Stats(val meters: Double = 0.0, val movingMs: Long = 0)

// Titik ditulis per baris begitu diterima, jadi selamat kalau proses dimatikan.
object Store {
    fun current(dir: File) = File(dir, "current.csv")
    fun append(f: File, p: Point) = f.appendText("${p.time},${p.lat},${p.lng},${p.accuracy},${p.segment}\n")
    fun read(f: File): List<Point> = if (!f.exists()) emptyList() else f.readLines().mapNotNull {
        val c = it.split(",")
        runCatching { Point(c[0].toLong(), c[1].toDouble(), c[2].toDouble(), c[3].toFloat(), c[4].toInt()) }.getOrNull()
    }
    fun saved(dir: File) = dir.listFiles { f -> f.name.startsWith("act-") }.orEmpty().sortedByDescending { it.name }
    fun save(dir: File) { current(dir).renameTo(File(dir, "act-${System.currentTimeMillis()}.csv")) }
}

fun stats(points: List<Point>): Stats {
    var meters = 0.0
    var moving = 0L
    var anchor: Point? = null
    var suspect: Point? = null   // titik terakhir yang ditolak sebagai lompatan
    val out = FloatArray(1)
    fun meters(x: Point, y: Point): Float {
        Location.distanceBetween(x.lat, x.lng, y.lat, y.lng, out)
        return out[0]
    }
    for (p in points) {
        if (p.accuracy > 25f) continue
        val a = anchor
        if (a == null || a.segment != p.segment) { anchor = p; continue }
        val d = meters(a, p)
        val s = (p.time - a.time) / 1000.0
        if (d < 3f || s <= 0) { suspect = null; continue }  // jitter saat diam
        if (d / s > 25) {                       // lompatan GPS
            val q = suspect
            // dua titik yang saling cocok berarti acuannya yang salah
            if (q != null && q.segment == p.segment && p.time > q.time && meters(q, p) / ((p.time - q.time) / 1000.0) <= 25) {
                anchor = p
                suspect = null
            } else suspect = p
            continue
        }
        suspect = null
        meters += d
        if (d / s > 0.5) moving += p.time - a.time  // auto-pause sederhana
        anchor = p
    }
    return Stats(meters, moving)
}
