package com.dayflow.app.ui.feature.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.dayflow.app.domain.update.ReleaseNotes
import com.dayflow.app.platform.update.UpdatePhase
import com.dayflow.app.platform.update.UpdateUiState
import com.dayflow.app.ui.components.GlassCard
import com.dayflow.app.ui.components.glass
import com.dayflow.app.ui.components.pressable
import com.dayflow.app.ui.theme.Df
import com.dayflow.app.ui.theme.DfType
import com.dayflow.app.ui.theme.DaySection
import com.dayflow.app.ui.theme.PriorityColors
import com.dayflow.app.ui.theme.sectionPalette
import java.util.Locale

/** What the buttons of the update UI do. [openNotes] is null on the details screen itself. */
class UpdateHandlers(
    val update: () -> Unit,
    val cancel: () -> Unit,
    val later: () -> Unit,
    val dismissFailure: () -> Unit,
    val openInstallSettings: () -> Unit,
    val openNotes: (() -> Unit)?,
)

internal fun formatBytes(n: Long): String {
    val mb = n / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format(Locale.getDefault(), "%.1f MB", mb)
    else String.format(Locale.getDefault(), "%d KB", n / 1024)
}

internal fun displayVersion(tag: String): String = tag.removePrefix("v").removePrefix("V")

@Composable
internal fun PillButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false) {
    val p = sectionPalette(DaySection.FOUNDATION, Df.colors.isDark)
    val shape = RoundedCornerShape(50)
    val base = modifier.heightIn(min = 44.dp).pressable(onClick = onClick)
    Box(
        if (filled) base.clip(shape).background(p.accent) else base.glass(shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = DfType.bodyMedium, color = if (filled) p.onAccent else Df.colors.textPrimary, modifier = Modifier.padding(horizontal = 18.dp))
    }
}

@Composable
private fun ProgressBar(progress: Float) {
    val accent = sectionPalette(DaySection.FOUNDATION, Df.colors.isDark).accent
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(Df.colors.hairline)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0.02f, 1f)).clip(RoundedCornerShape(50)).background(accent))
    }
}

/** The state-dependent part shared by the Home card and the details screen. */
@Composable
internal fun UpdateActions(state: UpdateUiState, h: UpdateHandlers) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when (state.phase) {
            UpdatePhase.DOWNLOADING -> {
                ProgressBar(state.progress)
                Text(
                    "Downloading ${formatBytes(state.bytesRead)} of ${formatBytes(state.bytesTotal)}",
                    style = DfType.bodySmall, color = Df.colors.textSecondary,
                )
                Row { PillButton("Cancel", h.cancel) }
            }
            UpdatePhase.VERIFYING -> {
                ProgressBar(1f)
                Text("Checking the downloaded file\u2026", style = DfType.bodySmall, color = Df.colors.textSecondary)
            }
            UpdatePhase.NEEDS_PERMISSION -> {
                Text(
                    "Android needs your permission before DAYFLOW can install updates. Tap Open settings, switch on " +
                        "\u201CAllow from this source\u201D, then come back. The downloaded update is kept.",
                    style = DfType.bodySmall, color = Df.colors.textSecondary,
                )
                Row { PillButton("Open settings", h.openInstallSettings, filled = true) }
            }
            UpdatePhase.AWAITING_APPROVAL -> {
                Text(
                    "Android is asking you to confirm the update. You must approve it in the Android install screen; " +
                        "DAYFLOW cannot install anything without your approval. Your data stays on the phone.",
                    style = DfType.bodySmall, color = Df.colors.textSecondary,
                )
            }
            UpdatePhase.FAILED -> {
                state.message?.let { Text(it, style = DfType.bodySmall, color = PriorityColors.Critical) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state.release != null && state.retryable) PillButton("Try again", h.update, filled = true)
                    PillButton("Dismiss", h.dismissFailure)
                }
            }
            else -> {
                state.message?.let { Text(it, style = DfType.bodySmall, color = Df.colors.textSecondary) }
                if (state.release != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Update", h.update, filled = true)
                        h.openNotes?.let { PillButton("Release notes", it) }
                        PillButton("Later", h.later)
                    }
                }
            }
        }
    }
}

/** Non-intrusive update card at the top of Home. Never blocks anything and can be postponed. */
@Composable
fun UpdateCard(state: UpdateUiState, handlers: UpdateHandlers, modifier: Modifier = Modifier) {
    val release = state.release ?: return
    val accent = sectionPalette(DaySection.FOUNDATION, Df.colors.isDark).accent
    GlassCard(modifier.fillMaxWidth(), tint = accent, raised = true) {
        Text("DAYFLOW UPDATE AVAILABLE", style = DfType.label, color = accent)
        Spacer(Modifier.height(6.dp))
        Text("Version ${displayVersion(release.tag)}", style = DfType.titleSmall, color = Df.colors.textPrimary)
        val summary = ReleaseNotes.summary(release.notes)
        if (summary.isNotEmpty()) {
            Spacer(Modifier.height(2.dp))
            Text(summary, style = DfType.bodySmall, color = Df.colors.textSecondary, maxLines = 2)
        }
        Spacer(Modifier.height(12.dp))
        UpdateActions(state, handlers)
    }
}
