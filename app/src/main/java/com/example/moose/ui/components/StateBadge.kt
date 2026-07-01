package com.example.moose.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlarmOff
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Icon
import com.example.moose.ui.viewmodel.BadgeState

@Composable
fun StateBadge(
    state: BadgeState,
    text: String = when (state) {
        BadgeState.BLOCKED -> "Blocked"
        BadgeState.NOT_BLOCKED -> "Not blocked"
        BadgeState.EXCEPTION -> "Exception"
    }
) {
    val containerColor = when (state) {
        BadgeState.BLOCKED -> Color(0xFFF4DBD7)
        BadgeState.NOT_BLOCKED -> Color(0xFFDBEEDB)
        BadgeState.EXCEPTION -> Color(0xFFF5E8CC)
    }
    val contentColor = when (state) {
        BadgeState.BLOCKED -> Color(0xFF9B1C1C)
        BadgeState.NOT_BLOCKED -> Color(0xFF1E6B32)
        BadgeState.EXCEPTION -> Color(0xFF8A5A00)
    }
    val icon = when (state) {
        BadgeState.BLOCKED -> Icons.Filled.Cancel
        BadgeState.NOT_BLOCKED -> Icons.Filled.CheckCircle
        BadgeState.EXCEPTION -> Icons.Filled.LockOpen
    }

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = contentColor)
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
fun ScheduleBadge(active: Boolean) {
    val containerColor = if (active) Color(0xFFDDEEFF) else Color(0xFFE6E6E6)
    val contentColor = if (active) Color(0xFF1565C0) else Color(0xFF616161)
    val icon = if (active) Icons.Filled.AlarmOn else Icons.Filled.AlarmOff
    val text = if (active) "Active" else "Inactive"

    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = contentColor)
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}
