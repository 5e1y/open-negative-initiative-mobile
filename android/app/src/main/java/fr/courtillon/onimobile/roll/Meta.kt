package fr.courtillon.onimobile.roll

/** A roll's photo count and prepared count as it was left, then its photo total, the open photo and its place. */
data class Meta(val count: Int, val ready: Int, val total: Int? = null, val index: Int? = null, val pos: Int? = null) {
    fun text() = listOfNotNull(count, ready, total, index, pos).joinToString(";")

    companion object {
        /** The two fields written before the open photo was kept, or all five; anything else is no meta. */
        fun of(text: String?): Meta? {
            val v = text?.split(';')?.map { it.toIntOrNull() ?: return null } ?: return null
            return when (v.size) {
                2 -> Meta(v[0], v[1])
                5 -> Meta(v[0], v[1], v[2], v[3], v[4])
                else -> null
            }
        }
    }
}
