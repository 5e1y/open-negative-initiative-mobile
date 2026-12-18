package fr.courtillon.onimobile.ds

import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import fr.courtillon.onimobile.R
import kotlin.math.PI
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

    /**
     * `Colour`: the neutral stack, hollow < ground < raised < lifted, a surface one step from its parent, then its veils;
     * every one a grey (R = G = B), so the photo holds the only colour and no ambient light reaches a screen.
     */
    object Colour {
        val hollow = Studio.Keys.socket
        val ground = Studio.Palette.canvas
        val raised = Studio.Palette.panel
        val lifted = Studio.Palette.keycap
        val hand = Studio.Palette.hand
        val pressed = Studio.Palette.pressed
        /** A latch's lit lamp: the scanner's phosphor, not a green. */
        val latch = Studio.Palette.latch
        val screen = Studio.Palette.screen
        val separator = Studio.Palette.separator
        val track = Studio.Palette.track
        val rail = Studio.Sliders.rail
        val railLit = Studio.Sliders.railLit
        val skeleton = Studio.Palette.hand
        val scrim = Studio.Palette.sheetScrim
        val white = Studio.Sliders.white
        val black = Studio.Sliders.black
    }

    /** The words' and glyphs' inks, from the most read down; `full` is the measure's white. */
    object Ink {
        val primary = Studio.Palette.text
        val secondary = Studio.Palette.textSecondary
        // The phone's own: the studio's 0x87 cannot be told from secondary's 0x8C at a phone's distance.
        val tertiary = Color(0x5CFFFFFF)
        val full = Color(0xFFF2F2F2)
        /** A chosen thing's words, a bar's glyphs. */
        val selected = Studio.Palette.selected
        val onFill = Studio.Sliders.white
        val onLight = Studio.Sliders.gripInk.second
        val onWarning = Studio.Palette.onAwaited

        /** `of` as a disabled control shows it. */
        fun disabled(of: Color): Color = of.copy(alpha = of.alpha * State.disabled)
    }

    /** The hues that mean something: the accent marks the next step, once a screen. */
    object Signal {
        val accent = Studio.Palette.accent
        val warning = Studio.Palette.warning
        val awaited = Studio.Palette.awaited
        val destructive = Studio.Palette.destructive
    }

    /**
     * The hues a track is lit in, physical and muted, each pair one family of lightness (L* 65 to 80): blue and yellow
     * the blackbody's ends at 9000 K and 2500 K, so no ramp sits on the accent's hue.
     */
    object Ramp {
        val blue = Color(0xFF9DBBFF)
        val yellow = Color(0xFFFFB46B)
        val green = Color(0xFF8DB894)
        val magenta = Color(0xFFC48DBE)
        val red = Color(0xFFE58A82)
        val cyan = Color(0xFF8CCFD6)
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
        /** A surface square to the screen's edge, a sheet docked down its side. */
        val none = 0.dp
        val track = 6.dp
        val badge = 8.dp
        val card = 12.dp
        val control = phone(Studio.Keys.keyRadius)
        val group = 22.dp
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

        /** Every role scaled alike, so the desktop's steps between them hold and a readout stays under its label. */
        private fun sized(points: Float): TextUnit = (points * PHONE).roundToInt().sp
    }

    /** Opacities of a state, never of a colour. */
    object State {
        // The phone's own, a touch above the studio's 0.36 so a disabled word still reads in daylight.
        const val disabled = 0.38f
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
        /** Only opacity tweens: in this fast, out faster. */
        const val fadeInMs = 120
        const val fadeOutMs = 90
        /** One control's Before: the photo without it in, back out, and the strike drawn through its value. */
        const val peekInMs = 80
        const val peekOutMs = 120
        const val strikeMs = 160
        /**
         * SETTLE (chrome: folds, bands, a print turning) and REVEAL (the view fitting), as damping and stiffness; w1-06's
         * `DS.Spring.SETTLE` and `REVEAL` once it lands.
         */
        const val settleDamping = Tokens.Motion.settleDamping
        val settleStiffness = stiffness(Tokens.Motion.settleResponse)
        const val revealDamping = Tokens.Motion.revealDamping
        val revealStiffness = stiffness(Tokens.Motion.revealResponse)
    }

    /**
     * Springs by what they do, from the studio's responses and dampings: `reveal` brings a thing to its place and never
     * overshoots, `grab` swells a thing held, `pop` lets one go.
     */
    object Spring {
        val reveal = spring<Float>(Tokens.Motion.revealDamping, stiffness(Tokens.Motion.revealResponse))
        val grab = spring<Float>(Tokens.Motion.grabDamping, stiffness(Tokens.Motion.grabResponse))
        val pop = spring<Float>(Tokens.Motion.liftDamping, stiffness(Tokens.Motion.liftResponse))
        /** A sheet, the island and the photo refitted beside them, under a key and after a release alike. */
        val sheet = spring<Float>(dampingRatio = 0.88f, stiffness = 380f)

        /** A spring's stiffness for a response in seconds, its mass one: (2π / response)². */
        private fun stiffness(response: Float): Float = (2 * PI.toFloat() / response).let { it * it }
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
        /** The hollow a key that is on sinks into, concentric in its cap's place. */
        val sunk = 40.dp
        /** `KEY_HOLD`: the shortest time a cap stays down, so a tap is seen. */
        const val holdMs = 140L
        /** A flat key that is on: its face lifted toward white, never the white of a selection. */
        val on = Studio.Palette.onFace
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
        val metalDark = Studio.Sliders.metal.first
        val metalLight = Studio.Sliders.metal.second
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
        /** Held this long on a control's first line without moving, the photo shows without it; its knob's ghost there. */
        const val holdMs = 350L
        const val ghost = 0.4f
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
        /** The hollow's floor and the pill raised in it, the tabs' own. */
        val floor = Studio.Palette.canvas
        val pill = Studio.Palette.pill
        /** A tab not taken: its words' ink, faded to over `fadeInMs`. */
        val unchosen = Color(0x73FFFFFF)
    }

    /**
     * KEYCAP (`cap`) acts: Button, the tabs' pill, the knobs. HOLLOW (`Hollow`) holds: Tabs, the switch's slot, the
     * rail, ValueRow, a sunk key. VEIL (`veil`) floats: Dialog, the sheets, the readout, Tag. Group is a surface step.
     */
    enum class Material { KEYCAP, HOLLOW, VEIL }

    /** The hollows' recipes, one set a well: today's tabs' well is the reference every other follows. */
    object HollowStyle {
        /** A well: its floor, its lit lip under its foot, its rim's shade and edge; the defaults are the tabs'. */
        data class Set(
            val floor: Color,
            val lip: Color,
            val shade: Color,
            /** How far down the shade reaches, the whole well if null. */
            val reach: Dp?,
            val edge: Color,
            /** The rail's lip fades to this under its foot: the studio's rail lip is a gradient, the tabs' a flat line. */
            val lipFoot: Color? = null,
            /** How far under the foot the lip shows: the rail's two dp, as the studio's slider well rises its lip. */
            val lipRise: Dp = Stroke.hairline,
            /** How many pixels the lip's corners round wider: the rail's lip, two dp deep, flares past its thin well. */
            val lipFlare: Float = 0f,
            /** A shade blurred and dropped is an inner shadow; unblurred, a gradient over `reach`. */
            val blur: Dp = 0.dp,
            val drop: Dp = 0.dp,
            /** The edge's line inside the border, or across it: the rail strokes its border, as the studio's track. */
            val edgeInside: Boolean = true,
        )

        /** A control's well, depth 1: the hollow's floor under the tabs' shade, edge and lip. */
        val control = Set(
            floor = Colour.hollow,
            lip = SliderStyle.lip,
            shade = TabsStyle.shade,
            reach = TabsStyle.reach + TabsStyle.drop,
            edge = TabsStyle.wellEdge,
        )
        /** The tabs' own, on the ground's floor, as they stand. */
        val tabs = control.copy(floor = Colour.ground)
        /** A switch's slot: its shade reaches without the tabs' drop. */
        val slot = tabs.copy(reach = TabsStyle.reach)
        /** A slider's rail: shaded down its whole height, its edge across its border, its lip a gradient a step deep. */
        val rail = Set(
            floor = Colour.rail,
            lip = SliderStyle.lip,
            shade = Color.Black.copy(alpha = SliderStyle.shade),
            reach = null,
            edge = SliderStyle.edge,
            lipFoot = Studio.Sliders.wellLip.second,
            lipRise = 2.dp,
            lipFlare = 1f,
            edgeInside = false,
        )
        /** A tray, depth 0.5: the ground's floor, a soft inner shade, the lip at half its light, no edge stroked. */
        val tray = Set(
            floor = Colour.ground,
            lip = SliderStyle.lip.copy(alpha = SliderStyle.lip.alpha / 2),
            // The phone's own: the studio draws no blurred well.
            shade = Color(0x40000000),
            reach = null,
            edge = Color.Transparent,
            blur = 4.dp,
            drop = Stroke.hairline,
        )
        /** A well's floor under the finger, a step toward the raised grey. */
        val pressedFloor = Color(0xFF121212)
    }

    /** A veil floating a fact: the raised grey, a lit hairline inside its top, the shadow it casts by what it is. */
    object VeilStyle {
        /** Its fill's opacity over the photo. */
        const val over = 0.92f
        val hairline = Color(0x1FFFFFFF)
        val hairlineDrop = 0.5.dp
        val hairlineBlur = 0.5.dp
        /** A sheet's shadow, wide and undropped; a small float's, tighter and dropped. */
        val sheetShadow = Color(0x66000000)
        val sheetBlur = 24.dp
        val floatShadow = Color(0x59000000)
        val floatBlur = 12.dp
        val floatDrop = 4.dp
    }

    /** A group of rows: a card one step above what it lies on, the veil's hairline, no shadow. */
    object GroupStyle {
        val radius = Radius.group
        val padding = Space.m
        val gap = 12.dp
    }

    /** A value that opens a picker, in a control's well. */
    object ValueRowStyle {
        val height = Touch.target
        val padding = Space.m
        val chevron = 16.dp
    }

    /** The phone's keycap of one shape (`cap`): its walls are blurred inner shadows in each wall's tint. */
    object CapStyle {
        /** The walls' blur, Android's radius: its Gaussian's sigma is `sigma` of it, moved `reach` of it inward. */
        val blur = 3.dp
        const val sigma = 0.577f
        const val reach = 0.6f
        /** A pressed cap's walls, as a share of its rest's blur. */
        const val pressed = 0.7f
        /** Caps made and kept, one a colour and size. */
        const val kept = 48
        /** The gap between keycaps laid side by side. */
        val gap = 8.dp
    }

    /** The haptic grammar (`Haptics.kt`): the words' gaps and lags in ms, their strengths, the carousel's curve. */
    object HapticStyle {
        /** The least gap between two words, a chapter aside; a later word inside it is dropped, never queued. */
        const val gapMs = 30L
        /** The lags inside a word, and the signature's tick after its commit. */
        const val chapterLagMs = 30
        const val landLagMs = 40
        const val refuseLagMs = 70
        const val signatureLagMs = 80L
        /** Files written within this window are felt as one tick. */
        const val mergeMs = 150L
        /** Each word's strengths, its echo's after it: a tick's own is the TICK primitive's amplitude. */
        const val tick = 0.5f
        const val chapter = 0.8f
        const val chapterEcho = 0.4f
        const val edge = 0.6f
        const val edgeClick = 0.5f
        const val rest = 0.6f
        const val land = 0.9f
        const val landEcho = 0.4f
        const val commit = 1f
        const val refuse = 0.6f
        /** The carousel's ticks: `loud` to `slow` rows a second, `soft` from `fast`, every other row past `skip`. */
        const val slow = 4f
        const val fast = 20f
        const val skip = 25f
        const val loud = 1f
        const val soft = 0.3f
        /** The rows a walk crosses before its rest lands, a fling always landing. */
        const val landRows = 3
        /** The share of a span that counts as standing on a limit. */
        const val on = 1e-4f
        /** A bound re-armed once the hand is this share of its span back from it. */
        const val rearm = 0.01f
        /** The share a pinch may fall short of what it asked before the engine is read as holding it at a bound. */
        const val held = 0.001f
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

    /** A dialog's window: the screen under its card dimmed this much, as the platform's own dim. */
    object DialogStyle {
        const val dim = 0.6f
        val veil = Color.Black.copy(alpha = dim)
        /** The card's side margin, past a screen's gutter, and its widest on a phone on its side. */
        val margin = Space.l
        val width = 560.dp
    }

    object SheetStyle {
        val radius = Radius.card
        val padding = Space.l
        val gap = Space.m
    }

    /**
     * The roll's strip under the photo: tiles of each frame's own shape sliding through the gate, a keycap pad fixed in
     * its middle, the edge print under them; and Prepare's flat-field picker, its tiles alike and the chosen one ringed.
     */
    object StripStyle {
        /** A tile's side across the roll's run: its height in the row, its width in the column beside a photo on its side. */
        val cross = 72.dp
        val column = 88.dp
        /** A frame's width over its height as a tile shows it, held between an upright and a wide frame; 3:2 unread. */
        const val aspectMin = 0.66f
        const val aspectMax = 1.6f
        const val aspectUnknown = 1.5f
        val gap = Space.s
        val radius = 6.dp
        /** How far the gate's pad reaches past the tile it holds, and its corners, the tile's a rim further out. */
        val rim = 6.dp
        val padRadius = radius + rim
        val padFace = Colour.raised
        /** The pad while the roll moves under it, and how far it swells as a frame opens. */
        const val padMoving = 0.7f
        const val breath = 1.025f
        /** A tile more than one frame from the gate. */
        const val beyond = 0.85f
        /** The air over the row, the edge print's line under it. */
        val air = Space.m
        val printLine = 12.dp
        val printInk = Ink.tertiary
        val printFaint = Color(0x30FFFFFF)
        val clear = Space.xs
        /** How far the tiles dissolve into the ground at an end with more to scroll. */
        val fade = Space.l
        /** The air under the strip upright, and each side of its column on its side. */
        val margin = Space.s + Space.xs
        val columnWidth = column + margin * 2
        /** A release slower than this, a second, is no flick: the nearest frame takes the gate. */
        val flick = 400.dp
        /** How long the roll rests on a frame before it opens. */
        const val restMs = 250L
        /** Tiles landing within the window come up this far apart, each over `developMs` from `developBlur`. */
        const val revealStaggerMs = 40L
        const val revealWindowMs = 100L
        const val developMs = 220
        val developBlur = 6.dp
        /** A stand-in giving way to the picture it stood for. */
        const val handoverMs = 160
        /** A skeleton's breath, from `Colour.skeleton` to this and back. */
        val skeletonLit = Color(0x18FFFFFF)
        const val breathMs = 1600
        /** The strip stepped back while a dial turns or Before shows: its share, its shift, how long it stays after. */
        const val back = 0.30f
        val backShift = Space.xs
        const val backOutMs = 160
        const val backInMs = 220
        const val backHoldMs = 400L
        /** The flat-field picker's tiles, three by two, and the chosen one's ring a step out from it. */
        val pickTile = 104.dp
        val pickHeight = pickTile * 2 / 3
        val pickRing = Stroke.emphasis
        val pickRingGap = Space.xs
        val pickRingInk = Studio.Palette.text
        val hover = Studio.Sliders.marker
        /** The room kept round every tile for the chosen one's ring, and the ring's least air to anything past it. */
        val ringRoom = pickRingGap + pickRing
        /** The band under each tile its work mark stands in, at its right: grey, never blue, never over the photo. */
        val markBand = 12.dp
        val markInk = Ink.secondary
        val markDot = 4.dp
        val markCheckWidth = 7.dp
        val markCheckHeight = 5.dp
        val markCheckStroke = 1.25.dp
        val markRing = 5.dp
        val markRingStroke = 1.dp
        /** An export's written marks popping in, from the open tile outwards, one `markStaggerMs` after the last. */
        const val markFrom = 0.6f
        const val markDamping = 0.6f
        const val markStiffness = 800f
        const val markStaggerMs = 30L
    }

    /**
     * The export sheet's ending: what is kept as a figure in the title face (smaller on its side or a narrow column), the
     * folder's chip, the folded details, the keys at its foot, and the figure's count and fade.
     */
    object ExportStyle {
        val figure = 56.sp
        val figureLine = 56.sp
        val figureSide = 36.sp
        val figureSideLine = 36.sp
        /** Under this content width the figure takes its side size. */
        val figureFits = 320.dp
        val figureTracking = (-0.02).em
        val chip = 32.dp
        val chipRadius = 16.dp
        val chipGlyph = 16.dp
        val chipPadding = 12.dp
        /** The head's close keycap, View's keycap beside Share, the gap over the foot. */
        val close = 40.dp
        val view = 112.dp
        val gap = Space.s + Space.xs
        val chevron = 12.dp
        /** The log's privacy line under its key. */
        val privacy = 11.sp
        const val detailsLines = 6
        const val countMs = 500
        const val fadeMs = 160
    }

    /**
     * Rotate and Mirror moving the photo: a snapshot turned and flipped over the stage's ground, handed back to the
     * engine's frame once it lays the new geometry, on `Motion`'s SETTLE and REVEAL; the fade is HANDOVER (w1-06's
     * `DS.Spring.HANDOVER` once it lands).
     */
    object TurnStyle {
        /** The print edge-on darkens this much, and its eye's distance in multiples of the density. */
        const val shade = 0.18f
        const val camera = 12f
        /** A frame later than this past the settle is logged; past `giveUpMs` the overlay fades without it. */
        const val lateMs = 600L
        const val giveUpMs = 3000L
        const val handoverMs = 160
        /** A quarter turn and a flip, in degrees. */
        const val quarter = 90f
        const val flip = 180f
    }

    /** A Prepare stopped early is written from the frames it read once this many of them voted for the roll. */
    object PrepareStyle {
        const val commitAtLeast = 3
    }

    /** Prepare's measuring window in white: the film it leaves out veiled, its corners and edges bars a finger finds. */
    object WindowStyle {
        val ink = Ink.full.copy(alpha = 0.9f)
        val corner = phone(Studio.Canvas.cropCorner)
        val cornerStroke = phone(Studio.Canvas.cropStroke)
        val edgeBar = phone(Studio.Canvas.cropEdge)
        val edge = Studio.Canvas.guideLine.dp
        val halo = Studio.Canvas.cropHalo.dp
        val haloInk = Studio.Canvas.contrastIdle
        /** The film outside the window, dimmed flat so the window reads. */
        const val shade = 0.55f
        val veil = Color.Black.copy(alpha = shade)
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
        val holePitch = 14.25.dp
        /** A frame left out of the roll's measure is shown at this share. */
        const val unvoted = 0.55f
        /** A frame's negative growing in as it lands. */
        const val landMs = 420
        const val landFrom = 0.85f
        /** The count, in the title face. */
        val count = 64.sp
        val countLine = 64.sp
        /** The beam passing down the window while a photo is read: its glow and its line. */
        val beamGlow = 36.dp
        val beamLine = 2.dp
        const val beamGlowInk = 0.30f
        /** The light table under the negative, its glow reaching this far past the frame at this share of white. */
        val tableGlow = 28.dp
        const val tableInk = 0.28f
    }

    /**
     * The roll ready on the Preparing screen, in ms from the finale's start: the marks fading, the big frame developing,
     * the strip's frames wiping to positives one after another, a check for the total, then the editor.
     */
    object FinaleStyle {
        /** How long the positives are waited for before the finale plays as a plain crossfade. */
        const val waitMs = 1500L
        const val fadeMs = 300f
        const val heroMs = 400f
        const val wipeMs = 240f
        const val staggerMs = 60f
        /** The total leaving, this far down, as the check comes in. */
        const val totalOutMs = 150f
        val slide = 8.dp
        const val eyebrowMs = 200f
        /** The editor opens this long after the start. */
        const val totalMs = 1200f
        /** With animations off: one crossfade, and the editor this long after the start. */
        const val reducedMs = 200f
        const val reducedOpenMs = 600f
        /** A finale reached while away: the stop key giving way to the open key. */
        const val heldMs = 200f
        /** The check's disc in white at this share, its glyph, and its spring in from this scale. */
        val check = 24.dp
        val checkGlyph = 14.dp
        const val checkFill = 0.16f
        const val checkFrom = 0.8f
        const val checkDamping = 0.6f
        const val checkStiffness = 500f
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
        /** How long a hold on a control at rest says so, and its tag's gap above the readout. */
        const val atRestMs = 1000L
        val peekGap = 6.dp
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
        /** On a phone on its side: the mark's column a third of the width. */
        const val sideShare = 0.34f
        const val pressed = 0.97f
        const val columns = 2
        const val wideColumns = 3
        /** A roll's export said on its cover: a pill on the keycap's grey. */
        val pill = 24.dp
        val pillPadding = Space.s
        val pillFill = Colour.lifted
        /** The hero's lower part shaded so its words read over any photo. */
        val shade = Color(0xE6000000)
        const val shadeFrom = 0.45f
    }

    /**
     * Compare held on the photo and split by a sideways slide: the split's entry and the release's fades, the lean that
     * reads a slide as sideways, the tags riding the seam and the room they need, the seam's inks as the engine lays them.
     */
    object CompareStyle {
        const val splitInMs = 120
        const val outMs = 120
        const val dominance = 1.5f
        val labelInset = 12.dp
        val labelGap = 8.dp
        val labelRoom = 48.dp
        val labelFade = 16.dp
        /** A pixel of white at 80 % on the seam, one of black at 35 % either side of it. */
        const val seamPx = 1f
        val seamInk = Color(0xCCFFFFFF)
        val seamShade = Color(0x59000000)
    }

    /**
     * The film base's loupe: a disc lifted over the pressing finger, the photo `magnify` times as shown under a
     * crosshair whose gap is the disc read, the bare film's colour in a swatch on its rim at `swatchAngle` (clockwise from noon).
     */
    object LoupeStyle {
        val diameter = 96.dp
        val lift = 72.dp
        val margin = 8.dp
        const val magnify = 4f
        val arm = 12.dp
        val gap = 4.dp
        val rim = 2.dp
        val dash = 6.dp
        val dashGap = 4.dp
        val swatch = 24.dp
        const val swatchAngle = 135f
        /** The caption's distance from the disc's edge. */
        val captionGap = 8.dp
        const val inMs = 120
        const val outMs = 160
        const val startScale = 0.9f
        /** The crosshair a pixel of white at 70 % on a pixel of black at 40 % either side of it. */
        const val crossPx = 1f
        val crossInk = Color(0xB3FFFFFF)
        val haloInk = Color(0x66000000)
        val rimInk = Color(0x4DFFFFFF)
        val swatchRing = Color(0x33FFFFFF)
        val captionInk = Color(0xB3FFFFFF)
        /** The caption's halo, so a white word reads over a pale film. */
        val captionHalo = Color(0x99000000)
        val captionBlur = 4f
    }

    /** A panel's idle control: its reason's gap under it, the key to Prepare's chevron and its touch height. */
    object PanelStyle {
        val reasonGap = 6.dp
        val chevron = 16.dp
        val reasonKey = 40.dp
    }

    object TagStyle {
        /** The raised grey seen through: a tag reads over any print and cuts no hole in it. */
        val fill = Colour.raised.copy(alpha = 0.72f)
        val height = 24.dp
        val padding = 10.dp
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

/** A spring's stiffness from its response, the seconds one oscillation takes undamped: (2π / response)². */
fun stiffness(response: Float): Float = (2f * PI.toFloat() / response).let { it * it }
