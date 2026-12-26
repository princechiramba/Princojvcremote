package za.princo.jvc
import android.app.*
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.*
import android.view.*
import android.widget.*

class MainActivity : Activity() {
  private var remote: Remote? = null
  private var online = false
  private lateinit var status: TextView
  private val prefs by lazy { getSharedPreferences("tv", 0) }

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(32, 32, 32, 32); setBackgroundColor(Color.rgb(18, 24, 48)) }
    status = TextView(this).apply { text = "Princo JVC: not connected"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE) }
    root.addView(status)
    fun row(vararg keys: Pair<String, Int>) {
      val r = LinearLayout(this)
      for ((label, code) in keys) r.addView(Button(this).apply {
        text = label; textSize = 14f; isAllCaps = false; setPadding(0, 0, 0, 0); minHeight = 0; minimumHeight = 0
        visibility = if (label.isEmpty()) View.INVISIBLE else View.VISIBLE
        setTextColor(if (label == "OK") Color.BLACK else Color.WHITE)
        background = GradientDrawable().apply { cornerRadius = 40f
          setColor(when (label) { "OK" -> Color.rgb(242, 184, 75); "Power" -> Color.rgb(176, 48, 64); else -> Color.rgb(42, 52, 92) }) }
        setOnClickListener { it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
          val r2 = remote
          if (!online || r2 == null) toast("Tap Find TV first") else when (code) {
            -1 -> r2.open("com.google.android.youtube.tv", "com.google.android.youtube")
            -2 -> r2.open("com.netflix.ninja", "com.netflix.mediaclient")
            -3 -> keyboard()
            else -> r2.key(code) } }
      }, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(8, 8, 8, 8) })
      root.addView(r, LinearLayout.LayoutParams(-1, 0, 1f))
    }
    root.addView(Button(this).apply { text = "Find TV"; setOnClickListener { find() } })
    row("YouTube" to -1, "Netflix" to -2, "Keyboard" to -3)
    row("Power" to 223, "Input" to 178, "Settings" to 176)
    row("" to 0, "▲" to 19, "" to 0)
    row("◀" to 21, "OK" to 23, "▶" to 22)
    row("" to 0, "▼" to 20, "" to 0)
    row("Back" to 4, "Home" to 3, "Menu" to 82)
    row("Vol +" to 24, "Mute" to 164, "CH +" to 166)
    row("Vol −" to 25, "Play/Pause" to 85, "CH −" to 167)
    row("1" to 8, "2" to 9, "3" to 10)
    row("4" to 11, "5" to 12, "6" to 13)
    row("7" to 14, "8" to 15, "9" to 16)
    row("Rewind" to 89, "0" to 7, "Forward" to 90)
    setContentView(root)
  }

  override fun onStart() { super.onStart(); prefs.getString("ip", null)?.let { connect(it) } }
  override fun onStop() { super.onStop(); remote?.close(); remote = null; online = false }
  private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

  private fun connect(ip: String) {
    remote?.close(); online = false; status.text = "Connecting to $ip…"
    var mine: Remote? = null
    mine = Remote(ip) { up -> runOnUiThread {
      if (mine !== remote) return@runOnUiThread
      online = up
      status.text = if (up) "Connected to $ip" else "No connection to $ip. Open EShareServer on the TV, then tap Find TV."
    } }
    remote = mine
  }

  private fun choose(ip: String) { prefs.edit().putString("ip", ip).apply(); connect(ip) }

  // Key codes for the characters a search box needs
  private fun keyFor(c: Char): Int? = when (val l = c.lowercaseChar()) {
    in 'a'..'z' -> 29 + (l - 'a')
    in '0'..'9' -> 7 + (l - '0')
    ' ' -> 62; ',' -> 55; '.' -> 56; '-' -> 69; '\'' -> 75; '/' -> 76; '@' -> 77
    else -> null
  }

  private fun keyboard() {
    val input = EditText(this).apply { hint = "Select the TV search box first"; isSingleLine = true
      inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD }
    var sent = ""
    input.addTextChangedListener(object : TextWatcher {
      override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
      override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
      override fun afterTextChanged(e: Editable?) {
        val now = e.toString().filter { keyFor(it) != null }
        val same = sent.commonPrefixWith(now).length
        repeat(sent.length - same) { remote?.key(67) }
        now.drop(same).forEach { remote?.key(keyFor(it)!!) }
        sent = now
      }
    })
    val d = AlertDialog.Builder(this).setTitle("Type on TV").setView(input)
      .setPositiveButton("Enter") { _, _ -> remote?.key(66) }
      .setNegativeButton("Close", null).create()
    d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
    d.show(); input.requestFocus()
  }

  private fun find() {
    val mine = java.net.NetworkInterface.getNetworkInterfaces().toList()
      .filter { it.name.startsWith("wlan") }.flatMap { it.inetAddresses.toList() }
      .firstOrNull { it is java.net.Inet4Address }?.hostAddress
      ?: return toast("Connect your phone to Wi-Fi first")
    val net = mine.substringBeforeLast('.')
    val list = ArrayAdapter<String>(this, android.R.layout.simple_list_item_1)
    val pool = java.util.concurrent.Executors.newFixedThreadPool(48)
    val dialog = AlertDialog.Builder(this).setTitle("Scanning $net.x")
      .setAdapter(list) { _, i ->
        choose(list.getItem(i)!!.substringAfter('\n')) }
      .setNeutralButton("Enter IP address") { _, _ ->
        val input = EditText(this).apply { hint = "$net.100" }
        AlertDialog.Builder(this).setTitle("TV IP address").setView(input)
          .setPositiveButton("Connect") { _, _ -> choose(input.text.toString().trim()) }.show() }
      .setOnDismissListener { pool.shutdownNow() }
      .show()
    val left = java.util.concurrent.atomic.AtomicInteger(254)
    for (n in 1..254) pool.execute {
      val ip = "$net.$n"
      val hit = runCatching {
        java.net.Socket().use { it.connect(java.net.InetSocketAddress(ip, 8121), 700) } }.isSuccess
      runOnUiThread {
        if (hit) list.add("EShare TV\n$ip")
        if (left.decrementAndGet() == 0) dialog.setTitle(if (list.isEmpty) "No TV found on $net.x" else "Choose your TV")
      }
    }
    pool.shutdown()
  }
}
