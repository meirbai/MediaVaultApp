package com.example.mediavaultapp.presentation.timer

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.CountDownTimer
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import com.example.mediavaultapp.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class TimerUiState(
    val minutes: String = "0",
    val seconds: String = "30",
    val totalSeconds: Long = 30L,
    val remainingSeconds: Long = 0L,
    val isRunning: Boolean = false,
    val waitingForPermission: Boolean = false,
    val permissionDenied: Boolean = false,
    val messageRes: Int? = null
)

@HiltViewModel
class TimerViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(TimerUiState())
    val uiState: StateFlow<TimerUiState> = _uiState.asStateFlow()

    private var timer: CountDownTimer? = null

    fun onMinutesChange(value: String) {
        if (value.length <= 3 && value.all(Char::isDigit)) {
            _uiState.update { it.copy(minutes = value, messageRes = null) }
        }
    }

    fun onSecondsChange(value: String) {
        if (value.length <= 2 && value.all(Char::isDigit)) {
            _uiState.update { it.copy(seconds = value, messageRes = null) }
        }
    }

    fun onSelectPreset(minutes: Int, seconds: Int) {
        if (_uiState.value.isRunning) return
        _uiState.update {
            it.copy(
                minutes = minutes.toString(),
                seconds = seconds.toString(),
                messageRes = null
            )
        }
    }

    fun onWaitingForPermission(waiting: Boolean) {
        _uiState.update { it.copy(waitingForPermission = waiting) }
    }

    fun permissionDenied() {
        _uiState.update {
            it.copy(
                waitingForPermission = false,
                permissionDenied = true,
                messageRes = R.string.timer_notifications_disabled
            )
        }
    }

    fun start() {
        val current = _uiState.value
        if (current.isRunning) return
        val m = current.minutes.toLongOrNull()
        val s = current.seconds.toLongOrNull()
        if (m == null || s == null || m !in 0..999 || s !in 0..59 || m * 60 + s == 0L) {
            _uiState.update { it.copy(messageRes = R.string.timer_invalid_duration) }
            return
        }
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            permissionDenied()
            return
        }

        val totalSeconds = m * 60 + s
        _uiState.update {
            it.copy(
                totalSeconds = totalSeconds,
                remainingSeconds = totalSeconds,
                isRunning = true,
                waitingForPermission = false,
                permissionDenied = false,
                messageRes = null
            )
        }
        timer = object : CountDownTimer(totalSeconds * 1000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                _uiState.update { it.copy(remainingSeconds = (millisUntilFinished + 999) / 1000) }
            }

            override fun onFinish() {
                _uiState.update {
                    it.copy(
                        remainingSeconds = 0L,
                        isRunning = false,
                        messageRes = R.string.timer_finished
                    )
                }
                showNotification()
            }
        }.start()
    }

    fun cancel() {
        timer?.cancel()
        timer = null
        _uiState.update {
            it.copy(
                remainingSeconds = 0L,
                isRunning = false,
                messageRes = null
            )
        }
    }

    private fun showNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionDenied()
            return
        }
        val manager = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(
                    "timer",
                    context.getString(R.string.timer_channel),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        val notification = NotificationCompat.Builder(context, "timer")
            .setSmallIcon(R.drawable.ic_timer_notification)
            .setContentTitle(context.getString(R.string.timer_finished))
            .setContentText(context.getString(R.string.timer_notification_text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(1001, notification)
    }

    override fun onCleared() {
        timer?.cancel()
    }
}
