package sk.docsorter.domain

/** "1.0.12" > "1.0.9"; predpona "v" a text za číslami sa ignorujú. */
fun isNewerVersion(remote: String, local: String): Boolean {
    fun parts(v: String) = v.trim().removePrefix("v").split('.').map { p ->
        p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
    }
    val a = parts(remote)
    val b = parts(local)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
