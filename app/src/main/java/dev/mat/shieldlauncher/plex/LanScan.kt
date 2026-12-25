package dev.mat.shieldlauncher.plex

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket

/**
 * Last resort for finding the server: who on the home network has Plex's port open. Needed when
 * plex.tv only knows addresses that don't work from here (a server in Docker) and it doesn't
 * answer local discovery either.
 */
object LanScan {
    private const val PORT = 32400
    private const val CONNECT_MS = 500

    /** The other 253 addresses beside [own] ("192.168.2.128" → "192.168.2.1".."254"). */
    fun neighbours(own: String): List<String> {
        val prefix = own.substringBeforeLast('.')
        return (1..254).map { "$prefix.$it" }.filter { it != own }
    }

    /** "http://<ip>:32400" for each device with the port open, this one included. */
    suspend fun find(): List<String> = withContext(Dispatchers.IO) {
        val own = runCatching {
            NetworkInterface.getNetworkInterfaces().asSequence().filter { it.isUp && !it.isLoopback && !it.isVirtual }
                .flatMap { it.inetAddresses.asSequence() }.filterIsInstance<Inet4Address>()
                .filter { it.isSiteLocalAddress }.mapNotNull { it.hostAddress }.toList()
        }.getOrDefault(emptyList())
        val limit = Semaphore(48)
        coroutineScope {
            (own.flatMap(::neighbours) + "127.0.0.1").distinct().map { ip ->
                async { limit.withPermit { ip.takeIf { open(it) } } }
            }.awaitAll()
        }.filterNotNull().map { "http://$it:$PORT" }
    }

    private fun open(ip: String) = runCatching { Socket().use { it.connect(InetSocketAddress(ip, PORT), CONNECT_MS) } }.isSuccess
}
