package com.dayflow.app.ui.feature.tasks

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.ui.graphics.vector.ImageVector
import com.dayflow.app.domain.model.TaskKind
import com.dayflow.app.ui.theme.DaySection

/**
 * The four Tasks lanes, in dial order (clockwise from the top). Everything the dial and the header need to
 * describe a lane lives here, so adding a lane later is a one-place change.
 */
enum class Lane(
    val label: String,
    val section: DaySection,
    val icon: ImageVector,
    /** Header text when the lane has nothing today. */
    val emptySummary: String,
    /** Optional lanes never count against the day. */
    val optional: Boolean = false,
    /** Appended to "3 of 5 done", e.g. " today" for habits. */
    val doneSuffix: String = "",
) {
    FOUNDATION("Habits", DaySection.FOUNDATION, Icons.Rounded.LocalFireDepartment, "Build your routine", doneSuffix = " today"),
    IMPORTANT("Important", DaySection.IMPORTANT, Icons.Rounded.Flag, "Nothing critical today"),
    NORMAL("Targets", DaySection.NORMAL, Icons.Rounded.TaskAlt, "No targets yet"),
    EXTRA("Extra", DaySection.EXTRA, Icons.Rounded.AutoAwesome, "Optional, no pressure", optional = true);

    val taskKind: TaskKind? get() = when (this) {
        IMPORTANT -> TaskKind.IMPORTANT
        NORMAL -> TaskKind.NORMAL
        EXTRA -> TaskKind.EXTRA
        FOUNDATION -> null
    }
}
