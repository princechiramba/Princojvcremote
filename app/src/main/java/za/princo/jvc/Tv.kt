package za.princo.jvc
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

// EShareServer text commands on TCP 8121: name, argument, blank line
class Remote(private val host: String, private val onState: (Boolean) -> Unit) {
  @Volatile private var sock: Socket? = null
  @Volatile private var closed = false
  private val io = Executors.newSingleThreadScheduledExecutor()

  private fun write(name: String, arg: String) {
    val s = sock ?: return
    runCatching { s.getOutputStream().apply { write("$name\r\n$arg\r\n\r\n".toByteArray()); flush() } }
      .onFailure { runCatching { s.close() } }
  }
  private fun send(name: String, arg: String) { if (!closed) io.execute { write(name, arg) } }

  init { Thread {
    val s = Socket()
    try {
      s.connect(InetSocketAddress(host, 8121), 3000)
      s.tcpNoDelay = true; sock = s
      if (!closed) {
        send("sayHello", "Princo JVC")
        io.scheduleAtFixedRate({ write("HeartBeat", "live") }, 3, 3, TimeUnit.SECONDS)
        onState(true)
        val buffer = ByteArray(1024)
        while (s.getInputStream().read(buffer) >= 0) {}
      }
    } catch (e: Exception) {}
    runCatching { s.close() }
    if (!closed) onState(false)
  }.start() }

  // Short gap so fast typing is not dropped
  fun key(code: Int) { if (!closed) io.execute { write("KEYEVENT", code.toString()); Thread.sleep(40) } }
  // TV and phone package names are both sent; the TV opens the installed one
  fun open(vararg apps: String) = apps.forEach { send("STARTAPPEVNET", it) }
  fun close() { closed = true; runCatching { sock?.close() }; io.shutdown() }
}
