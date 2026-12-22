package com.alialanbaki.iraqidomino.net

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class LanRoomManager(
    private val tcpPort: Int = 8888,
    private val discoveryPort: Int = 8889,
    private val roomName: String = "IraqiDominoRoom"
) {
    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val clientWriters = ConcurrentHashMap<Int, PrintWriter>()
    private var nextSeat = 1

    fun startHost(onMessage: (seat: Int, json: JSONObject) -> Unit) {
        if (running.getAndSet(true)) return
        serverSocket = ServerSocket(tcpPort)

        Thread {
            DatagramSocket().use { udp ->
                udp.broadcast = true
                while (running.get()) {
                    try {
                        val payload = JSONObject()
                            .put("type", "ROOM_ANNOUNCE")
                            .put("roomName", roomName)
                            .put("port", tcpPort)
                            .put("humans", nextSeat)
                            .toString()
                            .toByteArray()
                        val packet = DatagramPacket(
                            payload,
                            payload.size,
                            InetAddress.getByName("255.255.255.255"),
                            discoveryPort
                        )
                        udp.send(packet)
                        Thread.sleep(1500)
                    } catch (_: Exception) { }
                }
            }
        }.start()

        Thread {
            while (running.get()) {
                try {
                    val socket = serverSocket?.accept() ?: break
                    handleClient(socket, onMessage)
                } catch (_: Exception) { }
            }
        }.start()
    }

    private fun handleClient(socket: Socket, onMessage: (Int, JSONObject) -> Unit) {
        Thread {
            try {
                val seat = synchronized(this) {
                    if (nextSeat > 3) null else nextSeat++
                }
                val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                val writer = PrintWriter(socket.getOutputStream(), true)
                if (seat == null) {
                    writer.println(JSONObject().put("type", "ROOM_FULL"))
                    socket.close()
                    return@Thread
                }
                clientWriters[seat] = writer
                writer.println(JSONObject().put("type", "JOIN_OK").put("seatIndex", seat))

                var line: String?
                while (running.get() && reader.readLine().also { line = it } != null) {
                    onMessage(seat, JSONObject(line!!))
                }
            } catch (_: Exception) { }
        }.start()
    }

    fun broadcast(json: JSONObject) {
        val raw = json.toString()
        clientWriters.values.forEach { it.println(raw) }
    }

    fun stop() {
        running.set(false)
        serverSocket?.close()
        clientWriters.clear()
        nextSeat = 1
    }
}
