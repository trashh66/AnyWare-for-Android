package app.anyware.lan

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

class LanServerTest {

    private val uploads = mutableListOf<Pair<String, String>>()
    private var settings: Map<String, String> = emptyMap()

    private val server = LanServer(object : LanHandler {
        override fun onConfigUpload(fileName: String, text: String): String { uploads += fileName to text; return "Saved as FR" }
        override fun onSettings(form: Map<String, String>): String { settings = form; return "Saved" }
        override fun statusJson() = """{"configs":1}"""
        override fun reportJson() = """{"entries":[]}"""
    })

    @Before fun start() { assertTrue(server.start()) }
    @After fun stop() { server.stop() }

    private fun call(path: String, method: String = "GET", body: String? = null): Pair<Int, String> {
        val conn = URL("http://127.0.0.1:${server.port}$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        if (body != null) { conn.doOutput = true; conn.outputStream.use { it.write(body.toByteArray()) } }
        val code = conn.responseCode
        val text = (if (code < 400) conn.inputStream else conn.errorStream).bufferedReader().readText()
        return code to text
    }

    @Test fun rejectsMissingToken() {
        assertEquals(403, call("/").first)
        assertEquals(403, call("/status?t=wrong").first)
    }

    @Test fun servesPageAndStatus() {
        val (code, html) = call("/?t=${server.token}")
        assertEquals(200, code)
        assertTrue(html.contains("VPN files"))
        assertEquals("""{"configs":1}""", call("/status?t=${server.token}").second)
    }

    @Test fun acceptsConfigUpload() {
        val conf = "[Interface]\nPrivateKey = abc\n\n[Peer]\n# FR#12\nEndpoint = 1.2.3.4:51820\n"
        val (code, text) = call("/upload?t=${server.token}&name=wg-FR-12.conf", "POST", conf)
        assertEquals(200, code)
        assertEquals("Saved as FR", text)
        assertEquals("wg-FR-12.conf" to conf, uploads.single())
    }

    @Test fun parsesSettingsForm() {
        call("/settings?t=${server.token}", "POST", "tmdb=abc%2B123&home=gb&audio=en")
        assertEquals(mapOf("tmdb" to "abc+123", "home" to "gb", "audio" to "en"), settings)
    }

    @Test fun reportIsADownload() {
        val conn = URL("http://127.0.0.1:${server.port}/report.json?t=${server.token}").openConnection() as HttpURLConnection
        assertEquals(200, conn.responseCode)
        assertTrue(conn.getHeaderField("Content-Disposition").contains("anyware-report.json"))
    }
}
