package com.dayflow.app.ui.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dayflow.app.domain.update.NoteKind
import com.dayflow.app.domain.update.ReleaseNotes
import com.dayflow.app.platform.update.UpdatePhase
import com.dayflow.app.ui.components.GlassBackButton
import com.dayflow.app.ui.components.GlassCard
import com.dayflow.app.ui.theme.DaySection
import com.dayflow.app.ui.theme.Df
import com.dayflow.app.ui.theme.DfType
import com.dayflow.app.ui.theme.SectionTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Update details: versions, release date and the real GitHub release notes. */
@Composable
fun UpdateScreen(onBack: () -> Unit, modifier: Modifier = Modifier, vm: UpdateViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val handlers = UpdateHandlers(
        update = vm::update, cancel = vm::cancel, later = { vm.later(); onBack() },
        dismissFailure = vm::dismissFailure,
        openInstallSettings = { runCatching { ctx.startActivity(vm.installSettingsIntent()) } },
        openNotes = null,
    )
    val release = state.release

    SectionTheme(DaySection.FOUNDATION) {
        Column(modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                GlassBackButton(onBack)
                Text("Update", style = DfType.title, color = Df.colors.textPrimary, modifier = Modifier.padding(start = 4.dp))
            }
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    GlassCard(Modifier.fillMaxWidth(), raised = true) {
                        Text("INSTALLED", style = DfType.label, color = Df.colors.textTertiary)
                        Text("Version ${state.installed.name} (${state.installed.code})", style = DfType.titleSmall, color = Df.colors.textPrimary)
                        Spacer(Modifier.height(12.dp))
                        if (release != null) {
                            Text("AVAILABLE", style = DfType.label, color = Df.section.accent)
                            Text(release.title, style = DfType.titleSmall, color = Df.colors.textPrimary)
                            Text(
                                listOfNotNull(
                                    "Version ${displayVersion(release.tag)}",
                                    formatDate(release.publishedAt),
                                    formatBytes(release.apkSize),
                                ).joinToString("  \u00B7  "),
                                style = DfType.mono, color = Df.colors.textSecondary,
                            )
                        } else {
                            Text(
                                if (state.phase == UpdatePhase.CHECKING) "Checking GitHub\u2026" else "You have the latest version.",
                                style = DfType.bodyMedium, color = Df.colors.textPrimary,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        UpdateActions(state, handlers)
                    }
                }
                if (release != null) {
                    val lines = ReleaseNotes.parse(release.notes)
                    item { Text("Release notes", style = DfType.title, color = Df.colors.textPrimary, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) }
                    if (lines.isEmpty()) {
                        item { Text("The author did not write release notes for this version.", style = DfType.bodySmall, color = Df.colors.textTertiary, modifier = Modifier.padding(start = 4.dp)) }
                    }
                    items(lines) { line ->
                        when (line.kind) {
                            NoteKind.HEADING -> Text(line.text, style = DfType.titleSmall, color = Df.colors.textPrimary, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
                            NoteKind.BULLET -> Text("\u2022  ${line.text}", style = DfType.body, color = Df.colors.textSecondary, modifier = Modifier.padding(start = 8.dp))
                            NoteKind.TEXT -> Text(line.text, style = DfType.body, color = Df.colors.textSecondary, modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                }
                item { Spacer(Modifier.navigationBarsPadding()) }
            }
        }
    }
}

private fun formatDate(iso: String?): String? {
    if (iso == null) return null
    return runCatching {
        Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }.getOrNull()
}
