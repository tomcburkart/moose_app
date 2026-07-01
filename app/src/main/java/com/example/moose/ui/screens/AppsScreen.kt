package com.example.moose.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.moose.data.AppInfo
import com.example.moose.ui.components.StateBadge
import com.example.moose.ui.viewmodel.BadgeState
import com.example.moose.ui.viewmodel.AppsViewModel

@Composable
fun AppsScreen(
    modifier: Modifier = Modifier,
    onAppClick: (String) -> Unit = {},
    viewModel: AppsViewModel = viewModel()
) {
    val apps by viewModel.installedApps.collectAsState()
    val managedApps by viewModel.managedApps.collectAsState()
    val appsWithSchedules by viewModel.appsWithSchedules.collectAsState()
    val blockedPackages by viewModel.blockedPackages.collectAsState()
    val managedPackages = remember(managedApps, appsWithSchedules) {
        managedApps + appsWithSchedules
    }
    val (managedList, unmanagedList) = remember(apps, managedPackages) {
        apps.partition { it.packageName in managedPackages }
    }

    if (apps.isEmpty()) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator()
        }
        return
    }

    LazyColumn(modifier = modifier.fillMaxSize()) {
        items(managedList, key = { it.packageName }) { appInfo ->
            AppRow(
                appInfo = appInfo,
                isManaged = appInfo.packageName in managedApps,
                hasSchedule = appInfo.packageName in appsWithSchedules,
                isBlocked = appInfo.packageName in blockedPackages,
                onToggle = { viewModel.toggleManaged(appInfo.packageName) },
                onClick = { onAppClick(appInfo.packageName) }
            )
        }

        if (managedList.isNotEmpty() && unmanagedList.isNotEmpty()) {
            item {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
            }
        }

        items(unmanagedList, key = { it.packageName }) { appInfo ->
            AppRow(
                appInfo = appInfo,
                isManaged = appInfo.packageName in managedApps,
                hasSchedule = appInfo.packageName in appsWithSchedules,
                isBlocked = appInfo.packageName in blockedPackages,
                onToggle = { viewModel.toggleManaged(appInfo.packageName) },
                onClick = { onAppClick(appInfo.packageName) }
            )
        }
    }
}

@Composable
private fun AppRow(
    appInfo: AppInfo,
    isManaged: Boolean,
    hasSchedule: Boolean,
    isBlocked: Boolean,
    onToggle: () -> Unit,
    onClick: () -> Unit
) {
    val bitmap = remember(appInfo.packageName) {
        appInfo.icon.toBitmap().asImageBitmap()
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = appInfo.label,
                modifier = Modifier.size(48.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = appInfo.label,
                    style = MaterialTheme.typography.bodyLarge
                )
                if (isManaged) {
                    StateBadge(state = if (isBlocked) BadgeState.BLOCKED else BadgeState.NOT_BLOCKED)
                }
            }
            if (hasSchedule) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = "Has block schedule",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Switch(
                checked = isManaged,
                onCheckedChange = { onToggle() }
            )
        }
    }
}


