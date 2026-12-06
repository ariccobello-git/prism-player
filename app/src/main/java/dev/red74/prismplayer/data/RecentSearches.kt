package dev.red74.prismplayer.data

/** The last words searched for, newest first: shown on the empty search page so a search takes one press, not typing. */
object RecentSearches {
    const val MAX = 6
    private const val MIN_LENGTH = 2

    fun push(current: List<String>, term: String): List<String> {
        val clean = term.trim().replace('\n', ' ')
        if (clean.length < MIN_LENGTH) return current
        return (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(MAX)
    }

    fun decode(raw: String?): List<String> = raw.orEmpty().split('\n').map { it.trim() }.filter { it.length >= MIN_LENGTH }.take(MAX)

    fun encode(list: List<String>): String = list.joinToString("\n")
}
