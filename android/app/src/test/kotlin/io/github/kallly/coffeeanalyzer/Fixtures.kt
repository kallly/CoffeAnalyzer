package io.github.kallly.coffeeanalyzer

import io.github.kallly.coffeeanalyzer.core.Bean
import io.github.kallly.coffeeanalyzer.core.Brew
import io.github.kallly.coffeeanalyzer.core.Entry
import io.github.kallly.coffeeanalyzer.core.Grinder
import io.github.kallly.coffeeanalyzer.core.Machine
import io.github.kallly.coffeeanalyzer.core.Origin
import java.time.LocalDateTime
import java.time.ZoneId

/** Données fictives, communes aux captures et aux tests. */
object Fixtures {
    fun at(day: Int, hour: Int = 8): Long = LocalDateTime.of(2026, 12, day, hour, 12).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    val grinder = Grinder("g", "Moulin à main", numeric = true, min = 0.0, max = 70.0)
    val chemex = Machine("m1", "chemex", "Chemex")
    val espresso = Machine("m2", "espresso", "Expresso", mapOf("temperature" to "read", "preinfusion" to "manual"))
    val moka = Machine("m3", "moka", "Italienne")
    val press = Machine("m4", "french_press", "Française")
    val machines = listOf(chemex, espresso, press, moka)

    val beans = listOf(
        Bean("b1", "Éthiopie Guji", "Atelier du Port", mapOf("roast" to "light", "roast_date" to "2026-12-16", "process" to "natural", "country" to "Éthiopie", "announced" to "floral,fruity,fruity.berry")),
        Bean("b2", "Blend maison", "Atelier du Port", mapOf("roast" to "medium_dark", "roast_date" to "2026-12-08")),
        Bean("b3", "Brésil Cerrado", null, mapOf("roast" to "medium")),
    )

    private fun values(origin: Origin, vararg v: Pair<String, Any>) = v.associate { it.first to Entry(it.second.toString(), origin) }

    val chemexDone = Brew(
        "c0", "m1", "chemex", "b1", grinderId = "g", startedAt = at(26), finishedAt = at(26, 9), step = 2,
        values = values(Origin.ENTERED, "grind" to 41, "dose" to 30, "water" to 500, "water_temp" to 93, "cups" to 3, "pours" to 3, "bloom" to "yes", "bloom_water" to 60, "bloom_time" to 35, "pour_style" to "spiral", "filter_type" to "paper_white", "filter_rinsed" to "yes", "water_type" to "filtered", "served_with" to "black", "time_total" to 245, "yield" to 442, "rating" to 7.5),
    )
    val chemexDraft = Brew(
        "c1", "m1", "chemex", "b1", Origin.CARRIED, "g", startedAt = at(28), carriedFrom = "c0",
        values = values(Origin.CARRIED, "dose" to 30, "water" to 500, "cups" to 3, "bloom" to "yes", "bloom_water" to 60, "bloom_time" to 35, "pour_style" to "spiral", "filter_type" to "paper_white", "filter_rinsed" to "yes", "water_type" to "filtered", "served_with" to "black") +
            values(Origin.ENTERED, "grind" to 42, "water_temp" to 94),
    )
    val espressoDone = Brew(
        "e0", "m2", "espresso", "b2", grinderId = "g", startedAt = at(27), finishedAt = at(27),
        values = values(Origin.ENTERED, "grind" to 12, "dose" to 18, "time_total" to 27, "yield" to 38, "temp_read" to 93, "time_first" to 7, "rating" to 6.5),
    )
    val espressoDraft = Brew(
        "e1", "m2", "espresso", "b2", Origin.CARRIED, "g", startedAt = at(28), carriedFrom = "e0", step = 1,
        values = values(Origin.CARRIED, "grind" to 12, "dose" to 18) + values(Origin.ENTERED, "time_total" to 29, "yield" to 40, "flow_espresso" to "steady"),
    )
    val espressoCup = espressoDraft.copy(
        id = "e2", step = 2,
        values = espressoDraft.values + values(
            Origin.ENTERED, "crema_amount" to "good", "crema_color" to "hazelnut", "acidity" to 2, "aroma" to 4, "sweetness" to 3, "body" to 4, "bitterness" to 3,
            "aromas" to "chocolate,chocolate.dark,nutty", "defects" to "astringent:1", "rating" to 7.5, "redo" to "adjust",
        ),
    )
    val mokaDone = Brew("k0", "m3", "moka", "b3", startedAt = at(25), finishedAt = at(25), values = values(Origin.ENTERED, "rating" to 5))

    private fun shotOf(id: String, day: Int, hour: Int, temp: Int, time: Int, out: Int, acid: Int?, bitter: Int?, sweet: Int?, body: Int?, aroma: Int?, finish: Int?, rating: Double, aromas: String) = Brew(
        id, "m2", "espresso", "b2", grinderId = "g", startedAt = at(day, hour), finishedAt = at(day, hour), zone = "Europe/Paris",
        values = values(Origin.CARRIED, "grind" to 12, "dose" to 18, "basket" to "double", "tamp" to "normal") +
            values(Origin.ENTERED, *listOfNotNull(
                "temp_read" to temp, "time_total" to time, "yield" to out, "flow_espresso" to "steady", "crema_amount" to "good",
                acid?.let { "acidity" to it }, bitter?.let { "bitterness" to it }, sweet?.let { "sweetness" to it }, body?.let { "body" to it },
                aroma?.let { "aroma" to it }, finish?.let { "finish" to it }, "rating" to rating, "aromas" to aromas,
            ).toTypedArray()),
    )
    val sameA = shotOf("s1", 18, 8, 92, 28, 37, 2, 2, 4, 4, 4, 3, 8.0, "chocolate,chocolate.dark,nutty").copy(note = "Très rond, le meilleur de la semaine.", photos = listOf("tasse.jpg"))
    val sameB = shotOf("s2", 21, 14, 95, 26, 38, 1, 4, 2, 4, 3, 3, 6.0, "roasted,chocolate")
    val sameC = shotOf("s3", 24, 8, 93, 28, 37, 2, 3, 3, 4, 4, null, 7.5, "chocolate,nutty")
    val history = listOf(espressoDone, chemexDone, mokaDone, sameC, sameB, sameA,
        chemexDone.copy(id = "c9", startedAt = LocalDateTime.of(2026, 11, 29, 10, 4).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), values = chemexDone.values + values(Origin.ENTERED, "grind" to 45, "rating" to 8, "aromas" to "fruity,fruity.berry,floral")))

    /** Un paquet bien connu : 7 expressos, dont un raté, et un Chemex. */
    val wellKnown = listOf(
        sameA, sameB, sameC,
        shotOf("w1", 10, 8, 93, 27, 36, 2, 3, 4, 4, 4, 3, 7.0, "chocolate,nutty"), shotOf("w2", 12, 8, 93, 29, 36, 2, 2, 3, 5, 4, 4, 8.5, "chocolate,sweet"),
        shotOf("w3", 14, 8, 92, 28, 37, 1, 3, 3, 4, 3, 3, 7.0, "nutty"), shotOf("w4", 15, 8, 98, 14, 60, 5, 0, 0, 0, 1, 0, 2.0, "vegetal"),
        chemexDone.copy(id = "w5", beanId = "b2"),
    )

    /** 34 expressos simulés : mouture grossière = moins amer, plus acide ; plus de dose = plus de corps. */
    /** Goût « Vif et fruité » du catalogue. */
    val profile = io.github.kallly.coffeeanalyzer.core.Catalog.default.taste.profiles.first { it.id == "bright" }.target

    val simulated: List<Brew> = kotlin.random.Random(7).let { r ->
        fun t(x: Double) = Math.round(x + r.nextDouble(-.5, .5)).toInt().coerceIn(0, 5)
        List(34) { i ->
            // Un café sur six refait le précédent à l'identique.
            val k = if (i % 6 == 5) i - 1 else i
            val q = kotlin.random.Random(k); val grind = q.nextInt(8, 19); val dose = 15 + q.nextInt(0, 9) * .5; val temp = 90 + r.nextInt(0, 7)
            val bean = if (q.nextBoolean()) "b2" else "b1"; val light = bean == "b1"
            val bitter = t(5.0 - .33 * (grind - 8)); val acid = t(.6 + .27 * (grind - 8) + if (light) 1 else 0); val body = t(1.4 + .62 * (dose - 15)); val sweet = t(4.4 - Math.abs(grind - 13) * .5)
            Brew("z$i", "m2", "espresso", bean, grinderId = "g", startedAt = at(1, 8) + i * 68_000_000L, finishedAt = at(1, 8) + i * 68_000_000L,
                values = values(Origin.ENTERED, "grind" to grind, "dose" to dose, "basket" to "double", "tamp" to "normal", "temp_read" to temp, "time_total" to 36 - grind + r.nextInt(0, 5), "yield" to 36 + r.nextInt(0, 3),
                    "acidity" to acid, "bitterness" to bitter, "body" to body, "sweetness" to sweet, "aroma" to t(3.4), "finish" to t(3.0), "rating" to (4 + sweet * .8 + (if (bitter > 3) -1 else 0) + r.nextInt(0, 2)),
                    "aromas" to if (light) "fruity,floral" else "chocolate,nutty"))
        }
    }
}
