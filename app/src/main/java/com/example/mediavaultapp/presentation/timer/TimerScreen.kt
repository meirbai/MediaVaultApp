package com.example.mediavaultapp.presentation.timer

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediavaultapp.R
import com.example.mediavaultapp.presentation.AppTopBar
import com.example.mediavaultapp.presentation.ConfirmActionDialog
import com.example.mediavaultapp.presentation.theme.Spacing

private val TIMER_PRESETS = listOf(
    Triple("30 sec", 0, 30),
    Triple("1 min", 1, 0),
    Triple("5 min", 5, 0),
    Triple("15 min", 15, 0),
    Triple("30 min", 30, 0)
)

@Composable
fun TimerRoute(viewModel: TimerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    TimerScreen(
        uiState = uiState,
        onMinutesChange = viewModel::onMinutesChange,
        onSecondsChange = viewModel::onSecondsChange,
        onSelectPreset = viewModel::onSelectPreset,
        onWaitingForPermission = viewModel::onWaitingForPermission,
        onPermissionDenied = viewModel::permissionDenied,
        onStart = viewModel::start,
        onCancel = viewModel::cancel
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimerScreen(
    uiState: TimerUiState,
    onMinutesChange: (String) -> Unit,
    onSecondsChange: (String) -> Unit,
    onSelectPreset: (Int, Int) -> Unit,
    onWaitingForPermission: (Boolean) -> Unit,
    onPermissionDenied: () -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit
) {
    val context = LocalContext.current
    var showCancelConfirm by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onWaitingForPermission(false)
        if (granted) onStart() else onPermissionDenied()
    }

    if (showCancelConfirm) {
        ConfirmActionDialog(
            title = "Cancel active timer?",
            message = "Your sleep timer is still running. Are you sure you want to stop it?",
            confirmLabel = "Stop Timer",
            dismissLabel = "Keep Running",
            isDestructive = true,
            onConfirm = {
                showCancelConfirm = false
                onCancel()
            },
            onDismiss = { showCancelConfirm = false }
        )
    }

    Scaffold(topBar = { AppTopBar(title = "Sleep Timer") }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Spacing.large),
            verticalArrangement = Arrangement.spacedBy(Spacing.large),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val displaySeconds = if (uiState.isRunning) {
                uiState.remainingSeconds
            } else {
                ((uiState.minutes.toLongOrNull() ?: 0L) * 60L) + (uiState.seconds.toLongOrNull() ?: 0L)
            }
            val progress = if (uiState.isRunning && uiState.totalSeconds > 0L) {
                (uiState.remainingSeconds.toFloat() / uiState.totalSeconds.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }

            Box(
                modifier = Modifier.size(238.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .42f), CircleShape)
                    .padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 6.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.timer_countdown, displaySeconds / 60, displaySeconds % 60),
                        style = MaterialTheme.typography.displayMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (uiState.isRunning) "Counting down" else "Ready",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(Spacing.small, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                modifier = Modifier.fillMaxWidth()
            ) {
                TIMER_PRESETS.forEach { (label, mins, secs) ->
                    val selected = uiState.minutes == mins.toString() && uiState.seconds == secs.toString()
                    FilterChip(
                        selected = selected,
                        enabled = !uiState.isRunning,
                        onClick = { onSelectPreset(mins, secs) },
                        label = { Text(label) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.medium)) {
                OutlinedTextField(
                    value = uiState.minutes,
                    onValueChange = onMinutesChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Minutes") },
                    enabled = !uiState.isRunning && !uiState.waitingForPermission,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = uiState.seconds,
                    onValueChange = onSecondsChange,
                    modifier = Modifier.weight(1f),
                    label = { Text("Seconds") },
                    enabled = !uiState.isRunning && !uiState.waitingForPermission,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }

            AnimatedVisibility(visible = uiState.messageRes != null) {
                uiState.messageRes?.let { resId ->
                    Surface(
                        color = if (uiState.permissionDenied) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(Spacing.medium),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (uiState.permissionDenied) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Spacer(Modifier.height(Spacing.xs))
                            }
                            Text(
                                text = stringResource(resId),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = if (uiState.permissionDenied) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                            if (uiState.permissionDenied) {
                                TextButton(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                            data = Uri.fromParts("package", context.packageName, null)
                                        }
                                        runCatching { context.startActivity(intent) }
                                    }
                                ) {
                                    Text("Open App Settings")
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isRunning) {
                OutlinedButton(
                    onClick = { showCancelConfirm = true },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                ) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Spacer(Modifier.width(Spacing.small))
                    Text("Stop Timer")
                }
            } else {
                Button(
                    enabled = !uiState.waitingForPermission,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    onClick = {
                        if (!uiState.isRunning && !uiState.waitingForPermission) {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                onWaitingForPermission(true)
                                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onStart()
                            }
                        }
                    }
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(Spacing.small))
                    Text("Start Timer")
                }
            }
        }
    }
}
