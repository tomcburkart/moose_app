package com.example.moose.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.moose.data.db.UnlockTask
import com.example.moose.ui.theme.CheckGreen

/**
 * Dialog shown when the user tries to open a blocked app.
 *
 * Each task can be tapped to toggle its "done" state (green + strikethrough).
 * Once **all** tasks are ticked the block is released automatically via [onAllTasksDone].
 * Tapping outside the dialog or "Cancel" calls [onDismiss] without unblocking.
 *
 * @param appName       Display name of the app the user wants to open.
 * @param tasks         Tasks the user must complete.
 * @param onAllTasksDone Called automatically when every task has been ticked.
 * @param onDismiss     Called when the user cancels or taps outside.
 */
@Composable
fun TaskCheckDialog(
    appName: String,
    tasks: List<UnlockTask>,
    onAllTasksDone: () -> Unit,
    onDismiss: () -> Unit
) {
    var checkedIds by remember { mutableStateOf(emptySet<Int>()) }

    // Auto-release as soon as all tasks are ticked.
    val allDone = tasks.isNotEmpty() && tasks.all { it.id in checkedIds }
    LaunchedEffect(allDone) {
        if (allDone) onAllTasksDone()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Before opening $appName") },
        text = {
            Column {
                Text(
                    text = "Tap each task to mark it done:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                LazyColumn {
                    items(tasks, key = { it.id }) { task ->
                        val isChecked = task.id in checkedIds
                        TaskCheckItem(
                            task = task,
                            isChecked = isChecked,
                            onClick = {
                                checkedIds = if (isChecked) checkedIds - task.id
                                         else checkedIds + task.id
                            }
                        )
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun TaskCheckItem(
    task: UnlockTask,
    isChecked: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isChecked) CheckGreen.copy(alpha = 0.12f) else Color.Transparent
    val iconTint = if (isChecked) CheckGreen else MaterialTheme.colorScheme.onSurfaceVariant
    val textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isChecked) Icons.Filled.CheckCircle
                          else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = task.description,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = textDecoration
            )
        }
    }
}
