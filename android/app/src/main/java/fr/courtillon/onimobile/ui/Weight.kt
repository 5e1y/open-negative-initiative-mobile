package fr.courtillon.onimobile.ui

import fr.courtillon.onimobile.ds.WeightStyle
import fr.courtillon.onimobile.roll.ExportSession
import fr.courtillon.onimobile.roll.Plan
import fr.courtillon.onimobile.roll.RollModel
import fr.courtillon.onimobile.roll.plan

private const val NARROW = '\u202F'
private const val NO_BREAK = '\u00A0'

/** `bytes` to two significant figures, as far as an estimate is known. */
fun significant(bytes: Long): Long {
    var unit = 1L
    while (bytes / unit >= 100) unit *= 10
    return (bytes + unit / 2) / unit * unit
}

/** A size as `format`, the system's, writes it, its unit after a narrow no-break space in every language. */
fun sizeText(bytes: Long, format: (Long) -> String): String = format(bytes).replace(' ', NARROW).replace(NO_BREAK, NARROW)

/** An export's weight as `about` says it ("env. %1$s"): either format is an estimate until it is written. */
fun weightText(bytes: Long, format: (Long) -> String, about: String): String = about.format(sizeText(significant(bytes), format))

/** Whether an export of `bytes` does not fit in `free`, a tenth of the room kept; an unknown weight or room fits. */
fun lacksRoom(bytes: Long?, free: Long?): Boolean = bytes != null && free != null && bytes * 10 > free * WeightStyle.roomTenths

/** What the session's choices would weigh; a contact sheet, one file of a few megabytes, is not weighed. */
internal fun RollModel.weight(session: ExportSession): Long? = if (session.sheet) null else weight(session.roll, session.jpeg)

/** What the photos the key writes in `jpeg` or TIFF would weigh: of a roll exported before, those left alone. */
internal fun RollModel.going(session: ExportSession, jpeg: Boolean): Long? =
    if (session.sheet) null else weight(session.roll, jpeg)?.let(planned(session, jpeg)::share)

/** What the session's choices would write in `jpeg` or TIFF, read from the roll's marks. */
internal fun RollModel.planned(session: ExportSession, jpeg: Boolean): Plan =
    plan(marks, flat, photo?.index?.toInt(), session.roll, jpeg, session.prepared)

/** What the photo, or the whole `roll`, would weigh in the format chosen; none until the engine has weighed it. */
internal fun RollModel.weight(roll: Boolean, jpeg: Boolean): Long? =
    weights[roll]?.let { if (jpeg) it.jpeg else it.tiff }?.toLong()?.takeIf { it > 0 }
