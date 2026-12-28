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
}
