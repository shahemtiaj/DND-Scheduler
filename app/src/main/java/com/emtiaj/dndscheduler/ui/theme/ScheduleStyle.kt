package com.emtiaj.dndscheduler.ui.theme

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** Tile colours for schedules — calm, distinct, and readable with a white glyph. */
val ScheduleColors = listOf(
    Color(0xFF2F6BFF), // cobalt (brand)
    Color(0xFF5B5BD6), // indigo
    Color(0xFF0E9FA0), // teal
    Color(0xFFE08A00), // amber
    Color(0xFFE5484D), // rose
    Color(0xFF12A150), // emerald (prayer)
    Color(0xFF8E4EC6), // violet
    Color(0xFF5B6B84), // slate
)

fun scheduleColor(index: Int) = ScheduleColors[index.mod(ScheduleColors.size)]

val ScheduleIcons: List<Pair<String, ImageVector>> = listOf(
    "moon" to Icons.Rounded.Bedtime,
    "work" to Icons.Rounded.Work,
    "book" to Icons.AutoMirrored.Rounded.MenuBook,
    "mosque" to Icons.Rounded.Mosque,
    "meeting" to Icons.Rounded.Groups,
    "fitness" to Icons.Rounded.FitnessCenter,
    "car" to Icons.Rounded.DirectionsCar,
    "coffee" to Icons.Rounded.LocalCafe,
    "meal" to Icons.Rounded.Restaurant,
    "movie" to Icons.Rounded.Movie,
    "headphones" to Icons.Rounded.Headphones,
    "mindful" to Icons.Rounded.SelfImprovement,
    "spa" to Icons.Rounded.Spa,
    "kids" to Icons.Rounded.ChildCare,
    "bolt" to Icons.Rounded.Bolt,
)

fun scheduleIcon(key: String): ImageVector = ScheduleIcons.firstOrNull { it.first == key }?.second ?: Icons.Rounded.Bedtime
