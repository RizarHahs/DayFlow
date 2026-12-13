package com.dayflow.app.ui.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.dayflow.app.domain.model.Priority
import com.dayflow.app.ui.theme.*

/** Shared priority tint used by task editors, quick-add and task rows. */
fun priorityColor(p: Priority?): Color = when (p) {
    Priority.CRITICAL -> PriorityColors.Critical
    Priority.HIGH -> PriorityColors.High
    Priority.MEDIUM -> PriorityColors.Medium
    null -> PriorityColors.Medium
}

/** Reusable inline target input retained for the Tasks screen after the Home redesign. */
@Composable
internal fun InlineAdd(onAdd: (String) -> Unit) {
    val p = Df.section
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        val value = text.trim()
        if (value.isNotEmpty()) {
            onAdd(value)
            text = ""
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(p.soft)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Add, null, tint = p.accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = text,
            onValueChange = { text = it },
            singleLine = true,
            textStyle = DfType.body.copy(color = Df.colors.textPrimary),
            cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) {
                        Text("Add a target", style = DfType.body, color = Df.colors.textTertiary)
                    }
                    inner()
                }
            },
        )
    }
}
