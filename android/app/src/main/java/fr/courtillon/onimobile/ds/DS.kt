package fr.courtillon.onimobile.ds

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.courtillon.onimobile.R
import kotlin.math.roundToInt

/**
 * The studio's design system (`crates/oni-studio/src/ds`) group for group, bound to the generated `Studio` tokens so a
 * change of look on the desktop is one regeneration here; screens read `DS` through the components beside this file.
 */
object DS {
    /** A desktop length read at a phone's distance: a quarter larger, as iOS's body is to the Mac's. */
    const val PHONE = 1.25f

    /** A desktop length in points, at a phone's scale, rounded to a whole dp. */
    fun phone(points: Float): Dp = (points * PHONE).roundToInt().dp

    /** `Colour`: surfaces from back to front, then inks, then the meaning colours. */
    object Colour {
        val ground = Studio.Palette.panel
        val canvas = Studio.Palette.canvas
        val well = Studio.Palette.tile
        val raised = Studio.Palette.keycap
        val face = Studio.Palette.face
        val pill = Studio.Palette.pill
        val socket = Studio.Keys.socket
        val raisedHover = Studio.Palette.keycap
        val raisedPressed = Studio.Palette.keycap
        val ink = Studio.Palette.text
        val inkSecondary = Studio.Palette.textSecondary
        val inkTertiary = Studio.Palette.textTertiary
        val inkOnFill = Studio.Sliders.white
        val inkOnLight = Studio.Sliders.gripInk.second
        val inkOnWarning = Studio.Palette.onAwaited
        val warning = Studio.Palette.warning
        val warningSoft = Studio.Palette.warning
        val awaited = Studio.Palette.awaited
        val accent = Studio.Palette.accent
        /** A flat key that is on: its face lifted toward white, never the white of a selection. */
        val on = Studio.Palette.onFace
        val flat = Studio.Palette.flat
        val hand = Studio.Palette.hand
        val pressed = Studio.Palette.pressed
        val destructive = Studio.Palette.destructive
        val destructivePressed = Studio.Palette.destructive
        /** A latch's lit lamp and a switch's lit slot: the scanner's phosphor, not a green. */
        val confirm = Studio.Palette.latch
        val latch = Studio.Palette.latch
        val screen = Studio.Palette.screen
        val separator = Studio.Palette.separator
        val selected = Studio.Palette.selected
        val track = Studio.Palette.track
        val trackFill = Studio.Sliders.railLit
        val rail = Studio.Sliders.rail
        val railLit = Studio.Sliders.railLit
        val skeleton = Studio.Palette.hand
        val scrim = Studio.Palette.sheetScrim
        val white = Studio.Sliders.white
        val black = Studio.Sliders.black
        val metalDark = Studio.Sliders.metal.first
        val metalLight = Studio.Sliders.metal.second
        val channelRed = Studio.Sliders.channelRed
        val channelCyan = Studio.Sliders.channelCyan
        val channelBlue = Studio.Sliders.channelBlue
        val channelYellow = Studio.Sliders.channelYellow
        val channelGreen = Studio.Sliders.channelGreen
        val channelMagenta = Studio.Sliders.channelMagenta
    }

    object Space {
        val xxs = Studio.Layout.spaceXxs.dp
        val xs = Studio.Layout.spaceXs.dp
        val s = Studio.Layout.spaceSm.dp
        val m = Studio.Layout.spaceMd.dp
        val l = Studio.Layout.spaceLg.dp
    }

    /** The phone's own measures: the desktop's are a pointer's, these a thumb's. */
    object Touch {
        /** Android's least touch target. */
        val target = 48.dp
        /** The margin a screen keeps from the phone's sides. */
        val edge = Space.m
        /** How far from a corner a finger still takes it. */
        val reach = target
    }

    /** The radii the studio rounds with, by what they round. */
    object Radius {
        val track = 6.dp
        val badge = 8.dp
        val card = 12.dp
        val control = phone(Studio.Keys.keyRadius)
    }

    object Stroke {
        val hairline = 1.dp
        val line = Studio.Layout.rule.dp
        val emphasis = 2.dp
    }

    /** The studio's faces: ONI Sans for every word read, Zalando Sans Expanded Black for titles; scaled points. */
    object Type {
        val family = FontFamily(
            Font(R.font.oni_sans_regular, FontWeight.Normal),
            Font(R.font.oni_sans_medium, FontWeight.Medium),
            Font(R.font.oni_sans_semibold, FontWeight.SemiBold),
            Font(R.font.oni_sans_bold, FontWeight.Bold),
        )
        val brandFamily = FontFamily(Font(R.font.zalando_sans_expanded_black, FontWeight.Black))
        val regular = FontWeight.Normal
        val strong = FontWeight.SemiBold
        val label = sized(Studio.Text.labelSize)
        val labelLine = sized(Studio.Text.labelLine)
        val value = sized(Studio.Text.captionSize)
        val chip = sized(Studio.Text.captionSize)
        val captionLine = sized(Studio.Text.captionLine)
        val noteLine = sized(Studio.Text.noteLine)
        val title = sized(Studio.Text.headingSize)
        val section = sized(Studio.Text.titleSize)
        val sectionLine = sized(Studio.Text.titleLine)
        val heading = sized(Studio.Text.headingSize)
        val headingLine = sized(Studio.Text.headingLine)
        val headline = sized(Studio.Text.headlineSize)
        /** The air between capitals, which set tight read cramped. */
        val capsTrack = 1.sp

        /** Every role scaled alike, so the desktop's steps between them hold and a readout stays under its label. */
        private fun sized(points: Float): TextUnit = (points * PHONE).roundToInt().sp
    }

    /** Opacities of a state, never of a colour. */
    object State {
        const val disabled = Studio.Palette.disabled
        val idle = Studio.Palette.idle.first
        const val locked = Studio.Palette.locked
        /** A well's shade and a knob's edge at rest, a share of their strength under the hand. */
        const val relief = Studio.Sliders.reliefAtRest
    }

    object Motion {
        /** `motion::QUICK`, `SLIDE`, `SWEEP`, `RISE` and `GRAB` in milliseconds. */
        const val quickMs = 140f
        const val slideMs = 200f
        const val sweepMs = 1200f
        const val riseMs = 120f
        const val grabMs = 220f
        /** A screen coming in, from this share of its size, and the one it leaves fading. */
        const val screenMs = 320
        const val screenOutMs = 180
        const val screenFrom = 0.96f
        /** `motion::LIVELY`'s overshoot as a spring's damping ratio, the tabs' pill and a switch's knob. */
        const val lively = 0.62f
    }

    /** A key: a raised keycap for a commit, a flat key for the rest, a bare glyph in a bar. */
    object ButtonStyle {
        val height = Touch.target
        val smallHeight = Touch.target
        val radius = phone(Studio.Keys.keyRadius)
        val smallRadius = phone(Studio.Keys.keyRadius)
        val padding = phone(Studio.Keys.capPad)
        val smallPadding = Space.m
        val groupGap = Space.xs
        /** `plate`'s socket: the keys sit flush in it. */
        val socket = Studio.Keys.socket
        val plateInset = Studio.Keys.keyRing.dp
        val icon = phone(Studio.Layout.icon)
        val smallIcon = phone(Studio.Layout.icon)
        val label = Type.label
        val legend = Type.chip
        val weight = Type.strong
        val lamp = phone(Studio.Sliders.lamp)
        /** A keycap's socket ring, lit top wall and foot, and how far a press sinks it. */
        val ring = Studio.Keys.keyRing.dp
        // The desktop's small cap's walls, unscaled: on a phone's dense screen the full walls read as a thick rim.
        val wall = Studio.Keys.smallWall.dp
        val foot = Studio.Keys.smallFoot.dp
        val travel = Studio.Keys.keyTravel.dp
        val pressInset = Studio.Keys.keyPressInset.dp
        /** `KEY_HOLD`: the shortest time a cap stays down, so a tap is seen. */
        const val holdMs = 140L
    }

    object SliderStyle {
        val row = Touch.target
        val track = phone(Studio.Sliders.trackHeight)
        val trackRadius = phone(Studio.Sliders.trackHeight) / 2
        val knobWidth = phone(Studio.Sliders.knobWidth)
        val knobHeight = phone(Studio.Sliders.sliderHeight)
        val knobRadius = phone(Studio.Sliders.knobRadius)
        /** The knob's size as the touch target's share, kept for callers; the whole row takes the finger. */
        const val knobTouch = 1f
        val knobGrow = phone(Studio.Sliders.knobGrow)
        val grip = phone(Studio.Sliders.grip)
        val gripGap = phone(Studio.Layout.spaceXs)
        val wall = (Studio.Keys.smallWall - 1).dp
        val foot = (Studio.Keys.smallFoot - 1).dp
        val knob = Studio.Palette.keycap
        val knobEdge = Studio.Sliders.black
        val gripInk = Studio.Sliders.gripInk.first
        const val rampStart = 0.45f
        const val rampEnd = 0.9f
        /** A rail of hues rests this faint at its ends and clear `hueReach` in; the hand brings it out whole. */
        const val hueRest = Studio.Sliders.hueRest
        const val hueReach = Studio.Sliders.hueReach
        val shade = Studio.Sliders.railShade.first
        val edge = Studio.Sliders.trackEdge
        val lip = Studio.Sliders.wellLip.first
        /** The rest's tick and a notch's, shorter and fainter. */
        val restTick = phone(Studio.Sliders.ticks.first)
        val notchTick = phone(Studio.Sliders.ticks.second)
        val notchInk = Studio.Sliders.notchInk
        val labelGap = Space.xs
    }

    object SectionStyle {
        val inset = Touch.edge
        val before = Space.m
        val after = Space.m
        val gap = Space.s
        /** A block title's groove a line above its letters, its lit edge a line below. */
        val groove = Studio.Surfaces.groove
        val grooveLight = Studio.Surfaces.grooveLight
        val engrave = Studio.Surfaces.engrave.dp
        /** The fold's chevron, before the title, and the row it lies in. */
        val chevron = phone(Studio.Layout.chevronZone)
    }

    object TabsStyle {
        val height = Touch.target
        val radius = Touch.target / 2
        val inset = Studio.Surfaces.tabsInset.dp
        val pillRadius = Touch.target / 2
        val shade = Studio.Surfaces.tabsShade
        val reach = Studio.Surfaces.tabsReach.dp
        val drop = Studio.Surfaces.tabsDrop.dp
        val wellEdge = Studio.Surfaces.wellEdge
    }

    /** A surface raised off the window, a sheet's or a dialog's card: sheen, shade, lit edge and cast shadow. */
    object RaiseStyle {
        val sheen = Studio.Surfaces.raiseSheen.first
        const val shade = Studio.Surfaces.raiseShade
        val edge = Studio.Surfaces.raiseEdge
        val light = Studio.Surfaces.raiseLight
        val shadow = Studio.Surfaces.raiseShadow
        val drop = Studio.Surfaces.raiseDrop.dp
        val blur = Studio.Surfaces.raiseBlur.dp
        const val lightEnd = Studio.Surfaces.raiseLightEnd
    }

    /**
     * The phone's soft keycap: a convex face lit from above standing on the panel, the mirror of the tabs' hollow; its
     * top lifted toward white and its foot sunk toward black, a sheen over its upper half, a lit rim, a cast shadow.
     */
    object PillowStyle {
        const val lift = 0.10f
        const val sink = 0.22f
        /** How much darker a pressed face reads, and how much of its sheen it keeps. */
        const val pressedSink = 0.08f
        const val pressedSheen = 0.35f
        val sheen = Color(0x26FFFFFF)
        const val sheenReach = 0.55f
        const val sheenInset = 0.12f
        val rim = Color(0x33FFFFFF)
        val footRim = Color(0x66000000)
        val shadow = Color(0x8C000000)
        val drop = 3.dp
        val blur = 10.dp
        /** How far a press sinks the face. */
        val travel = 1.5.dp
        /** The gap between pillows laid side by side. */
        val gap = 8.dp
    }

    object SwitchStyle {
        val slot = phone(Studio.Sliders.switchSlot)
        val travel = phone(Studio.Sliders.switchTravel)
    }

    object FieldStyle {
        val height = Touch.target
        val radius = ButtonStyle.radius
        val padding = Space.s + Space.xs
    }

    object SheetStyle {
        val radius = Radius.card
        val padding = Space.l
        val gap = Space.m
    }

    /** The roll's strip under the photo: tiles a thumb picks, the open one ringed on the ground round it. */
    object StripStyle {
        val tile = 104.dp
        /** Three by two, as the desktop's strip: a 3:2 frame fills its tile and the ring stands even round it. */
        val height = tile * 2 / 3
        val gap = Space.s
        val radius = Radius.badge
        val ring = Stroke.emphasis
        val ringGap = Space.xs
        val ringInk = Studio.Palette.text
        val hover = Studio.Sliders.marker
    }

    /** Prepare's measuring window, in its own teal: its outside hatched, its corners and edges drawn as bars a finger finds. */
    object WindowStyle {
        val ink = Studio.Canvas.windowInk
        val corner = phone(Studio.Canvas.cropCorner)
        val cornerStroke = phone(Studio.Canvas.cropStroke)
        val edgeBar = phone(Studio.Canvas.cropEdge)
        val edge = Studio.Canvas.guideLine.dp
        val halo = Studio.Canvas.cropHalo.dp
        val haloInk = Studio.Canvas.contrastIdle
        val hatchTile = 12.dp
        val hatchStroke = 2.dp
        const val hatchInk = 0.6f
        /** The frame around the window, dimmed so the window reads, where a hatch is not drawn. */
        const val shade = 0.55f
    }

    /**
     * The roll as Prepare reads it: a strip of film, its base, its perforations and its edge print, each frame's
     * negative landing in it as it is measured, the last one large under the measuring window's beam.
     */
    object FilmStyle {
        /** A colour negative's base under the panel's light: its orange mask, deep; a black and white base's grey. */
        val base = Color(0xFF24160C)
        val monoBase = Color(0xFF1E1E1E)
        /** The edge print, Kodak's amber on a colour base, light grey on a black and white one. */
        val edgeInk = Color(0xFFE3A257)
        val monoEdgeInk = Color(0xFFA8A8A8)
        val hole = Studio.Palette.canvas
        val frameWidth = 108.dp
        val frameHeight = 72.dp
        val frameGap = 6.dp
        val frameRadius = 2.dp
        /** The band each side the perforations run in, a hole's size and the pitch between two. */
        val rail = 14.dp
        val holeWidth = 7.dp
        val holeHeight = 8.dp
        val holeRadius = 2.dp
        val holePitch = 13.dp
        /** A frame left out of the roll's measure is shown at this share. */
        const val unvoted = 0.55f
        /** A frame's negative growing in as it lands. */
        const val landMs = 420
        const val landFrom = 0.85f
        /** The count, in the title face, and how high its figures slide as one turns. */
        val count = 64.sp
        val countLine = 64.sp
        /** The beam sweeping the window while a frame is read: its glow, its line and one sweep's time. */
        val beamGlow = 36.dp
        val beamLine = 2.dp
        const val beamMs = 1600
        const val beamGlowInk = 0.45f
        /** The light table under the negative, its glow reaching this far past the frame at this share of white. */
        val tableGlow = 28.dp
        const val tableInk = 0.28f
    }

    /** A word over the photo: `marks::tag`, on black at 60 %. */
    /**
     * The photo's own gestures: the carousel a vertical drag walks, its rows and the travel a row takes, the detent a
     * sideways drag crosses for an option, and the readout laid over the photo while a value turns.
     */
    object DialStyle {
        val item = phone(32f)
        val step = phone(22f)
        val detent = phone(36f)
        val width = 340.dp
        val inset = Space.m
        val scrim = Color(0xB3000000)
        /** A row's ink lost per row away from the one lit, and the least it keeps. */
        const val fade = 0.16f
        const val floor = 0.1f
        /** The lens the lit row lies in, a breath taller than a row, and how it swells as a row lands. */
        val lens = phone(40f)
        const val pop = 1.045f
        const val popDamping = 0.42f
        const val popStiffness = 700f
        /** The drum: a row's lean per row away and its most, its shrink per row and its least, the eye's distance. */
        const val tilt = 11f
        const val tiltMax = 55f
        const val shrink = 0.035f
        const val shrinkFloor = 0.82f
        const val camera = 24f
        val blockTrack = 2.sp
        /** The whole track in this share of the photo's width at speed; slow, a fifth of that, in finger speed dp per ms. */
        const val reach = 1.1f
        const val fine = 0.2f
        const val fineSpeed = 0.12f
        const val fastSpeed = 0.7f
        /** The share of the track round a rest that catches the knob, and the wider share it must leave to be let go. */
        const val magnet = 0.012f
        const val magnetOff = 0.02f
        /** How far past a detent's half the finger goes before it is crossed, in detents, either way. */
        const val detentHold = 0.15f
        const val readoutMs = 1000L
        /** A flick's glide: its friction and the least speed, in rows a second, that glides; the column's stay and fade. */
        const val friction = 1f
        const val flingFloor = 1.5f
        const val lingerMs = 450L
        const val fadeMs = 220
        val readoutWidth = 420.dp
        /** The full panel's sheet: its share of a portrait screen, its width beside a landscape photo. */
        const val sheetShare = 0.62f
        val sheetSide = 380.dp
        /** The bar as a rail down the photo's left on a phone on its side. */
        val railGap = Space.m
    }

    /** The home screen: ONI's mark, the roll left last as a wide cover, the others in a grid of covers. */
    object HomeStyle {
        val mark = 72.sp
        val markLine = 72.sp
        val markTrack = (-2).sp
        val top = Space.l
        val gap = Space.m
        val cardRadius = 14.dp
        const val coverRatio = 1.5f
        const val heroRatio = 1.25f
        /** On a phone on its side: the hero a wide band, the mark's column a third of the width. */
        const val heroWideRatio = 2.4f
        const val sideShare = 0.34f
        const val pressed = 0.97f
        const val columns = 2
        const val wideColumns = 3
        /** The hero's lower part shaded so its words read over any photo. */
        val shade = Color(0xE6000000)
        const val shadeFrom = 0.45f
        val glow = Color(0x330A84FF)
        val glowRadius = 260.dp
    }

    object TagStyle {
        val fill = Color(0x99000000)
        val height = phone(20f)
        val padding = Space.s
    }

    object ProgressStyle {
        val height = Studio.Sliders.progressHeight.dp
        const val segment = Studio.Sliders.progressSegment
    }

    object StatusStyle {
        val height = Studio.Canvas.statusHeight.dp
    }

    /** `ScannerStyle`: the Lab keypad's keys and bands, the scanner's screen. */
    object ScannerStyle {
        val keyHeight = Tokens.Scanner.keyHeight
        val wideKey = Tokens.Scanner.wideKeyWidth
        val legend = Tokens.Scanner.keyLegendSize.value.sp
        val keyPadding = Tokens.Scanner.keyPaddingH
        val keyRadius = Radius.track
        val keyGap = Space.xxs
        const val keyHoldMs = ButtonStyle.holdMs
        val socketRadius = Radius.badge
        val socket = Studio.Keys.socket
        val capLight = Studio.Palette.keycap
        val bandDark = Tokens.Scanner.bandDark
        val bandLight = Tokens.Scanner.bandLight
        val bandRed = Tokens.Scanner.bandRed
        val bandCyan = Tokens.Scanner.bandCyan
        val bandGreen = Tokens.Scanner.bandGreen
        val bandMagenta = Tokens.Scanner.bandMagenta
        val bandBlue = Tokens.Scanner.bandBlue
        val bandYellow = Tokens.Scanner.bandYellow
        val bandCool = Tokens.Scanner.bandCool
        val bandWarm = Tokens.Scanner.bandWarm
        /** `LabKeyboard.band`: a fill this light in Rec. 709 luma takes the dark ink. */
        const val lightLuma = 0.55f
        val glass = Studio.Palette.screen
        val lcdInk = Studio.Sliders.lcdInk
        val screen = Tokens.Control.mainHistogramHeight
        val screenLabel = Studio.Prepare.crtLabelSize.sp
        val screenValue = Tokens.Scanner.screenValueSize.value.sp
        val scanlinePitch = Studio.Prepare.scanlinePitch.dp
        val scanline = Studio.Prepare.scanline
        val valueWeight = FontWeight.Bold
        val labelWeight = FontWeight.Medium
    }
}
