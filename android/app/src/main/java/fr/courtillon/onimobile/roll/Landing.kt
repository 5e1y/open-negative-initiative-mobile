package fr.courtillon.onimobile.roll

/**
 * The photo's first frame against the picture flown to its place: a frame landed under a flight is kept until the
 * flight is down, so the picture is never taken from the air.
 */
class Landing {
    var flying = false
    private var under: Int? = null

    /** Photo `photo`'s first frame has landed: whether its stand-in may go now. */
    fun landed(photo: Int): Boolean {
        if (flying) under = photo
        return !flying
    }

    /** The flight is down: the photo whose frame landed under it, whose stand-in goes now. */
    fun touchdown(): Int? {
        flying = false
        return under.also { under = null }
    }
}
