package com.github.idemichaela.hoppelauto.model

/** Etwas, das man in der Werkstatt auswählen kann. Preis 0 = von Anfang an frei. */
interface Part {
    val name: String
    val price: Int
}

/** Lackfarben. */
enum class CarColor(val argb: Int, override val price: Int = 0) : Part {
    RED(0xFFE5382E.toInt()),
    BLUE(0xFF2F86E0.toInt()),
    YELLOW(0xFFFFC825.toInt()),
    GREEN(0xFF43B649.toInt()),
    PINK(0xFFF46BAF.toInt()),
    PURPLE(0xFF8E55D6.toInt()),
    ORANGE(0xFFFF8A2B.toInt(), 80),
    TURQUOISE(0xFF22BFC0.toInt(), 80),
    WHITE(0xFFF7F5EE.toInt(), 100),
    BLACK(0xFF50565E.toInt(), 100),
    GOLD(0xFFE8B021.toInt(), 400),
}

/** Fahrverhalten aus Reifen und Fahrzeug, 1 = normal. [bounce]: 0 federt gar nicht. */
data class Handling(
    val speed: Float = 1f,
    val grip: Float = 1f,
    val bounce: Float = 0.15f,
    val weight: Float = 1f,
    /** Wie gut der Boden Anfahren und Bremsen überträgt. */
    val traction: Float = 1f,
    val gravity: Float = 1f,
) {
    /** Fahrverhalten in einer Landschaft. */
    fun on(world: World) = copy(speed = speed * world.speed, traction = world.traction, gravity = world.gravity)
}

/**
 * Schwere Fahrzeuge drehen sich in der Luft langsamer und hüpfen weniger, leichte überschlagen sich schneller.
 * Die gewählte Farbe bleibt beim Wechsel des Fahrzeugs erhalten.
 */
enum class Body(override val price: Int, val weight: Float = 1f, val speed: Float = 1f) : Part {
    PICKUP(0), BEETLE(0), JEEP(0),
    RIDE_ON(100, 0.55f, 0.88f), MOTORCYCLE(150, weight = 0.7f, speed = 1.05f),
    POLICE(200), BUS(250, weight = 1.3f, speed = 0.95f), AMBULANCE(300, 1.15f),
    TRUCK(350, weight = 1.4f, speed = 0.93f), TOW(400, 1.25f, 0.96f), RACER(400, weight = 0.9f, speed = 1.08f),
    EXCAVATOR(450, 1.9f, 0.86f), GARBAGE(500, 1.4f, 0.93f),
    MIXER(550, 1.7f, 0.88f), FIRE(600, 1.4f),
    TRANSPORTER(700, weight = 1.6f, speed = 0.9f), TRACTOR(800, weight = 1.2f, speed = 0.9f);

    /** Der Fahrer sitzt im Freien statt hinter einem Fenster. */
    val open get() = this == MOTORCYCLE || this == RIDE_ON
}

/** [speed], [grip] und [bounce] ergeben das Fahrverhalten, siehe [Handling]. */
enum class Wheel(
    override val price: Int,
    val radius: Float,
    val gap: Float,
    val speed: Float,
    val grip: Float,
    val bounce: Float,
) : Part {
    MONSTER(0, 44f, 18f, 0.95f, 1.1f, 0.32f),
    NORMAL(0, 31f, 0f, 1f, 1f, 0.12f),
    SPORT(0, 31f, 0f, 1.15f, 1.3f, 0.05f),
    STAR(150, 36f, 4f, 1.05f, 1.1f, 0.25f),
    DONUT(200, 36f, 4f, 1f, 1.05f, 0.45f),
    FLOWER(250, 36f, 4f, 0.95f, 1f, 0.5f),
    BALL(300, 38f, 6f, 1.05f, 1f, 0.5f),
    SMILEY(350, 40f, 8f, 1.1f, 1.15f, 0.3f),
    RAINBOW(500, 40f, 8f, 1.12f, 1.2f, 0.42f)
}

/** Aufkleber auf der Seite. */
enum class Sticker(override val price: Int) : Part {
    NONE(0), FLAMES(0), HEART(0), STAR(100), STRIPES(100), FLOWER(100),
    LIGHTNING(120), NUMBER(120), SMILEY(150), PAW(150), RAINBOW(200)
}

/** Etwas Lustiges auf dem Dach. */
enum class Extra(override val price: Int) : Part {
    NONE(0), FLAG(100), PROPELLER(150), PINWHEEL(150), SURFBOARD(200), GIFT(200), DUCK(250), RADAR(250), BUNNY(300),
    ROCKET(300), HELICOPTER(350), FERRIS_WHEEL(400), CAROUSEL(450), CROWN(500)
}

/** Hautfarben der Kinder, alle kostenlos. Auch auf der dunkelsten müssen Auge und Mund gut zu sehen sein. */
enum class Skin(val argb: Int) : Part {
    PALE(0xFFFFF1E6.toInt()), LIGHT(0xFFFFD9B0.toInt()), OCHRE(0xFFE9BC78.toInt()), BROWN(0xFFB97D52.toInt());

    override val price get() = 0
}

/** Tiere am Steuer. Sie bringen ihre [typicalHair] mit, danach ist jede möglich. */
enum class Animal(override val price: Int, val typicalHair: Hair) : Part {
    HAMSTER(200, Hair.CARAMEL), DOG(250, Hair.CARAMEL), DUCK(300, Hair.YELLOW), CAT(350, Hair.GREY), ROBOT(500, Hair.GREY)
}

/** Frisuren der Kinder, auch ohne Haare. */
enum class Hairstyle(override val price: Int) : Part {
    KID(0), BALD(0), LONG(0), PONYTAIL(0), BRAID(80), BUN(80), CURLS(80), SPIKY(80)
}

/** Kopfbedeckungen, sie passen auf jeden Kopf. */
enum class Hat(override val price: Int) : Part {
    HELMET(0), NONE(0), CAP(80), BOW(80), BEANIE(100), COWBOY(150), CHEF(150), PIRATE(200), HEADPHONES(200)
}

/** Haarfarbe der Kinder und Fellfarbe der Tiere. */
enum class Hair(val argb: Int, override val price: Int = 0) : Part {
    BROWN(0xFF7A4A28.toInt()), BLONDE(0xFFF5CF5B.toInt()), BLACK(0xFF3B3532.toInt()), RED(0xFFD9622B.toInt()),
    CARAMEL(0xFFDFA160.toInt()), YELLOW(0xFFFFD43B.toInt()), GREY(0xFFB4BECB.toInt()), WHITE(0xFFFBF8F2.toInt()),
    PINK(0xFFFF7FBF.toInt(), 80), BLUE(0xFF4FA8F0.toInt(), 80), GREEN(0xFF5CC45A.toInt(), 80)
}

/**
 * Landschaften. Die Werte wirken nur im Modus „Fahren“: Auf Eis rutscht das Auto ([traction]), Matsch bremst ([speed]),
 * unter Wasser und in den Wolken schwebt es über den Kuppen länger ([gravity]).
 */
enum class World(override val price: Int, val speed: Float = 1f, val traction: Float = 1f, val gravity: Float = 1f) : Part {
    MEADOW(0), SNOW(300, traction = 0.6f), MUD(400, 0.88f, 0.8f), NIGHT(500), CITY(700),
    CLOUDS(800, gravity = 0.85f), UNDERWATER(900, 0.92f, gravity = 0.75f)
}

/**
 * Das zusammengestellte Auto samt Fahrer. Die Vorgaben sind das Auto vom ersten Start.
 * Sitzt ein [animal] am Steuer, bleiben [skin] und [hairstyle] für das nächste Kind gemerkt.
 */
data class CarConfig(
    val body: Body = Body.PICKUP,
    val color: CarColor = CarColor.RED,
    val wheel: Wheel = Wheel.MONSTER,
    val sticker: Sticker = Sticker.FLAMES,
    val extra: Extra = Extra.NONE,
    val skin: Skin = Skin.LIGHT,
    val animal: Animal? = null,
    val hairstyle: Hairstyle = Hairstyle.KID,
    val hat: Hat = Hat.HELMET,
    val hair: Hair = Hair.BROWN,
) {
    /** Das Auto mit [part] statt des bisherigen Teils. */
    fun with(part: Part) = when (part) {
        is CarColor -> copy(color = part)
        is Body -> copy(body = part)
        is Wheel -> copy(wheel = part)
        is Sticker -> copy(sticker = part)
        is Extra -> copy(extra = part)
        is Skin -> withChild().copy(skin = part)
        is Animal -> if (part == animal) this else copy(animal = part, hair = part.typicalHair)
        // Tiere haben keine Frisur: Wer eine aussucht, möchte wieder ein Kind.
        is Hairstyle -> withChild().copy(hairstyle = part)
        is Hat -> copy(hat = part)
        is Hair -> copy(hair = part)
        else -> this
    }

    /** Mit Kind statt Tier am Steuer. Selbst gewählte Farben bleiben, das Fell des Tiers nicht. */
    private fun withChild() = if (animal == null) this else copy(animal = null, hair = if (hair == animal.typicalHair) Hair.BROWN else hair)

    /** Ist [part] gerade eingebaut? Haut und Frisur zählen nur, solange ein Kind fährt. */
    fun has(part: Part) = when (part) {
        is Skin -> animal == null && part == skin
        is Hairstyle -> animal == null && part == hairstyle
        else -> part == color || part == body || part == wheel || part == sticker || part == extra || part == animal || part == hat || part == hair
    }

    /** Fahrverhalten auf der Wiese, für andere Landschaften siehe [Handling.on]. */
    val handling get() = Handling(wheel.speed * body.speed, wheel.grip, wheel.bounce, body.weight)
}
