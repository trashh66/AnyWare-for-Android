package app.anyware.core.vpn

/** Config country detection. */
object ConfigCountry {
    /** Secure Core entry countries. */
    private val secureCoreEntries = setOf("CH", "IS", "SE")

    /** Two-part server names. */
    private val prefixed = Regex("""(?<![A-Z])([A-Z]{2})-([A-Z]{2})#\d+""")
    private val server = Regex("""(?<![A-Z])([A-Z]{2})(?:-FREE)?#\d+""")
    private val fileName = Regex("""(?:^|[^A-Za-z])([A-Za-z]{2})[-_#]?(?:free[-_#]?)?\d+(?:\.conf)?$""", RegexOption.IGNORE_CASE)

    fun guess(fileName: String, text: String): String? {
        val hay = text + "\n" + fileName.uppercase()
        prefixed.find(hay)?.let { m ->
            val (first, second) = m.destructured
            return normalize(if (first in secureCoreEntries) second else first)
        }
        server.find(hay)?.let { return normalize(it.groupValues[1]) }
        val base = fileName.substringAfterLast('/').removeSuffix(".conf")
        this.fileName.find("$base.conf")?.let {
            return it.groupValues[1].uppercase().takeIf { c -> c != "WG" }?.let(::normalize)
        }
        return null
    }

    /** Normalises country codes. */
    private fun normalize(code: String): String = if (code == "UK") "GB" else code
}
