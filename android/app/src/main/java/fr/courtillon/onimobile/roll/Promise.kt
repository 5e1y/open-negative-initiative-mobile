package fr.courtillon.onimobile.roll

/**
 * What a roll's cover promises a tap: PREPARE it never was, PARTIAL some photos still wait, AT the photo it opens on,
 * COUNT its photos when where it opens is not known, OPEN nothing known of it.
 */
enum class Promise { PREPARE, PARTIAL, AT, COUNT, OPEN }

fun promise(meta: Meta?): Promise = when {
    meta == null || meta.count <= 0 -> Promise.OPEN
    meta.ready <= 0 -> Promise.PREPARE
    meta.ready < meta.count -> Promise.PARTIAL
    meta.pos != null && meta.pos in 1..meta.count -> Promise.AT
    else -> Promise.COUNT
}
