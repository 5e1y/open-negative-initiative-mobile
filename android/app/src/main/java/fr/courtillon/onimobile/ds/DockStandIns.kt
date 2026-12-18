package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.spring
import kotlin.math.PI

// stand-in for w2-37 and w2-38: `DS.Spring`'s `reveal` and `sheet`, which those items add to DS.kt.
object SpringStandIn {
    val reveal = spring<Float>(Tokens.Motion.revealDamping, (2 * PI.toFloat() / Tokens.Motion.revealResponse).let { it * it })
    val sheet = spring<Float>(dampingRatio = 0.88f, stiffness = 380f)
}

// stand-in for w2-37 and w2-38: read as `DS.Spring.reveal`, so dropping this file changes no caller.
val DS.Spring get() = SpringStandIn
