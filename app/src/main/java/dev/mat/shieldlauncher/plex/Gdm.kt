package dev.mat.shieldlauncher.plex

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException

data class GdmReply(val machineId: String, val port: Int)

/**
 * Plex's local network discovery (GDM): ask the network for media servers; each answers
 * from its real home-network address, which plex.tv may not know (e.g. Docker setups).
 */
object Gdm {
    private const val PORT = 32414
    private val QUERY = "M-SEARCH * HTTP/1.1\r\n\r\n".toByteArray()

    fun parse(reply: String): GdmReply? {
        val headers = reply.lines().mapNotNull { line ->
            val i = line.indexOf(':'); if (i <= 0) null else line.substring(0, i).trim().lowercase() to line.substring(i + 1).trim()
        }.toMap()
        if (headers["content-type"] != "plex/media-server") return null
        val id = headers["resource-identifier"] ?: return null
        val port = headers["port"]?.toIntOrNull() ?: return null
        return GdmReply(id, port)
    }

    /** machineId → "http://<ip>:<port>" for every server that answers within [timeoutMs]. */
    suspend fun discover(timeoutMs: Int = 1500): Map<String, String> = withContext(Dispatchers.IO) {
        val found = mutableMapOf<String, String>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.broadcast = true
                socket.soTimeout = timeoutMs
                for (host in listOf("255.255.255.255", "239.0.0.250")) {
                    runCatching { socket.send(DatagramPacket(QUERY, QUERY.size, InetAddress.getByName(host), PORT)) }
                }
                val buf = ByteArray(2048)
                val end = System.currentTimeMillis() + timeoutMs
                while (System.currentTimeMillis() < end) {
                    val packet = DatagramPacket(buf, buf.size)
                    try { socket.receive(packet) } catch (_: SocketTimeoutException) { break }
                    parse(String(packet.data, 0, packet.length))?.let {
                        found.putIfAbsent(it.machineId, "http://${packet.address.hostAddress}:${it.port}")
                    }
                }
            }
        }
        found
    }
}
