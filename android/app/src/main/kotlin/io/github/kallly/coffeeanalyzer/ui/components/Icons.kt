package io.github.kallly.coffeeanalyzer.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Icônes au trait, tracées ici pour garder une seule épaisseur et un seul style. */
object Icons {
    private fun icon(name: String, vararg d: String) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            d.forEach {
                addPath(
                    PathParser().parsePathString(it).toNodes(), stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val Back = icon("back", "M15 5l-7 7 7 7")
    val Next = icon("next", "M9 5l7 7-7 7")
    val Down = icon("down", "M5 9l7 7 7-7")
    val Up = icon("up", "M5 15l7-7 7 7")
    val Close = icon("close", "M6 6l12 12M18 6L6 18")
    val Check = icon("check", "M5 12.5l4.5 4.5L19 7")
    val Plus = icon("plus", "M12 5v14M5 12h14")
    val Minus = icon("minus", "M5 12h14")
    val Timer = icon("timer", "M4.5 14a7.5 7.5 0 1 0 15 0a7.5 7.5 0 1 0-15 0", "M12 10v4l2.5 1.5M9.5 2.5h5M12 2.5v3")
    val Tips = icon("tips", "M12 5v9", "M12 18.9v.2")
    val Carried = icon("carried", "M4 12a8 8 0 1 0 2.6-5.9M4 4v5h5")
    val Settings = icon("settings", "M4 7h9M17 7h3M4 17h3M11 17h9", "M13 7a2 2 0 1 0 4 0a2 2 0 1 0-4 0", "M7 17a2 2 0 1 0 4 0a2 2 0 1 0-4 0")
    val Camera = icon("camera", "M4 8h3.5L9 5.5h6L16.5 8H20v11H4z", "M8.8 13.2a3.2 3.2 0 1 0 6.4 0a3.2 3.2 0 1 0-6.4 0")
    val Gallery = icon("gallery", "M4 5h16v14H4z", "M4 16l5-5 4 4 2.5-2.5L20 17", "M15.5 9v.1")
    val Trash = icon("trash", "M5 7h14M10 7V4.5h4V7M7 7l1 12.5h8L17 7")
    val Edit = icon("edit", "M5 19l1-4L16 5l3 3L9 18z")
    val Home = icon("home", "M4 11l8-7 8 7v9h-5.5v-5.5h-5V20H4z")
    val Bag = icon("bag", "M7 7h10l1.5 13h-13z", "M8 7V4h8v3", "M9.5 15.5c0-3 5-1.5 5-4.5")
    val History = icon("history", "M4.5 12a7.5 7.5 0 1 0 2.4-5.5L4.5 8.8", "M4.5 4.5v4.3h4.3", "M12 8v4.4l3 1.8")
    val Analysis = icon("analysis", "M12 3.5l7.4 4.25v8.5L12 20.5l-7.4-4.25v-8.5z", "M12 8l4 2.2-1 5-4.5.8L8 11z")
    val Undo = icon("undo", "M9 6L4.5 10.5 9 15", "M5 10.5h9a5 5 0 0 1 0 10h-3")
    val Share = icon("share", "M12 15V4M8 7.5L12 4l4 3.5", "M6 11H5v9h14v-9h-1")
    val Copy = icon("copy", "M9 8.5h10.5V20H9z", "M15 8.5V4H4.5v11.5H9")
    val Filter = icon("filter", "M4 6h16M7 12h10M10 18h4")
    val Repeat = icon("repeat", "M5 11V9a2 2 0 0 1 2-2h11M15 4l3 3-3 3", "M19 13v2a2 2 0 0 1-2 2H6M9 20l-3-3 3-3")
    val Flag = icon("flag", "M5 12h14M12 5v14")
}

@Composable
fun AppIcon(icon: ImageVector, description: String?, modifier: Modifier = Modifier, size: Dp = 22.dp, tint: Color = LocalContentColor.current) =
    Icon(icon, description, modifier.size(size), tint)
