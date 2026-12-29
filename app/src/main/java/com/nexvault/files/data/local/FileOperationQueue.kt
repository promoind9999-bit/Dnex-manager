package com.nexvault.files.data.local

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.nexvault.files.R
import com.nexvault.files.domain.model.FileOperationTask
import com.nexvault.files.domain.model.OperationStatus
import com.nexvault.files.domain.model.OperationType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class FileOperationQueue(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()

    private val _tasks = MutableStateFlow<List<FileOperationTask>>(emptyList())
    val tasks: StateFlow<List<FileOperationTask>> = _tasks.asStateFlow()

    private val _completedEvents = MutableSharedFlow<FileOperationTask>(extraBufferCapacity = 16)
    val completedEvents: SharedFlow<FileOperationTask> = _completedEvents.asSharedFlow()

    private var notificationCounter = 1001

    init {
        ensureNotificationChannel()
    }

    fun enqueue(
        type: OperationType,
        title: String,
        totalItems: Int = 1,
        block: suspend (progress: (itemName: String, processedItems: Int, totalItems: Int, processedBytes: Long, totalBytes: Long) -> Unit) -> Result<*>
    ): String {
        val task = FileOperationTask(
            type = type,
            title = title,
            totalItems = totalItems,
            status = OperationStatus.QUEUED
        )
        val notifId = notificationCounter++
        _tasks.update { listOf(task) + it.take(29) }

        val job = scope.launch {
            val startedAt = System.currentTimeMillis()
            var lastEmit = 0L

            updateTask(task.id) {
                it.copy(status = OperationStatus.RUNNING)
            }
            postNotification(notifId, title, "Preparing…", 0, indeterminate = true)

            try {
                val result = block { itemName, doneItems, total, doneBytes, totalBytes ->
                    val now = System.currentTimeMillis()
                    if (now - lastEmit >= 120L || doneItems == total) {
                        lastEmit = now
                        val elapsedSec = ((now - startedAt) / 1000.0).coerceAtLeast(0.1)
                        val speed = if (doneBytes > 0L) (doneBytes / elapsedSec).toLong() else 0L
                        val remainingBytes = (totalBytes - doneBytes).coerceAtLeast(0L)
                        val eta = if (speed > 0L && totalBytes > 0L) remainingBytes / speed else null

                        val pct = when {
                            totalBytes > 0L -> ((doneBytes.toFloat() / totalBytes) * 100).toInt().coerceIn(0, 100)
                            total > 0 -> ((doneItems.toFloat() / total) * 100).toInt().coerceIn(0, 100)
                            else -> 0
                        }

                        updateTask(task.id) {
                            it.copy(
                                currentItemName = itemName,
                                processedItems = doneItems,
                                totalItems = total,
                                processedBytes = doneBytes,
                                totalBytes = totalBytes,
                                speedBytesPerSec = speed,
                                etaSeconds = eta,
                                status = OperationStatus.RUNNING
                            )
                        }
                        val subtext = buildString {
                            append(itemName)
                            if (speed > 0L) {
                                append(" · ")
                                append(FileUtils.formatSpeed(speed))
                            }
                        }
                        postNotification(notifId, title, subtext, pct, indeterminate = false)
                    }
                }

                result.fold(
                    onSuccess = {
                        val completed = updateAndReturn(task.id) {
                            it.copy(
                                status = OperationStatus.COMPLETED,
                                processedItems = it.totalItems,
                                processedBytes = if (it.totalBytes > 0L) it.totalBytes else it.processedBytes,
                                speedBytesPerSec = 0L,
                                etaSeconds = 0L
                            )
                        }
                        postCompletedNotification(notifId, title, "Completed")
                        if (completed != null) _completedEvents.tryEmit(completed)
                    },
                    onFailure = { error ->
                        val failed = updateAndReturn(task.id) {
                            it.copy(
                                status = OperationStatus.FAILED,
                                errorMessage = error.message ?: "Operation failed",
                                speedBytesPerSec = 0L,
                                etaSeconds = null
                            )
                        }
                        postCompletedNotification(notifId, title, error.message ?: "Failed")
                        if (failed != null) _completedEvents.tryEmit(failed)
                    }
                )
            } catch (_: CancellationException) {
                val cancelled = updateAndReturn(task.id) {
                    it.copy(
                        status = OperationStatus.CANCELLED,
                        speedBytesPerSec = 0L,
                        etaSeconds = null
                    )
                }
                cancelNotification(notifId)
                if (cancelled != null) _completedEvents.tryEmit(cancelled)
            } catch (t: Throwable) {
                val failed = updateAndReturn(task.id) {
                    it.copy(
                        status = OperationStatus.FAILED,
                        errorMessage = t.message ?: "Unexpected error",
                        speedBytesPerSec = 0L,
                        etaSeconds = null
                    )
                }
                postCompletedNotification(notifId, title, t.message ?: "Failed")
                if (failed != null) _completedEvents.tryEmit(failed)
            } finally {
                jobs.remove(task.id)
            }
        }

        jobs[task.id] = job
        return task.id
    }

    fun cancel(taskId: String) {
        jobs[taskId]?.cancel()
    }

    fun clearFinished() {
        _tasks.update { list -> list.filter { it.isActive } }
    }

    private fun updateTask(id: String, transform: (FileOperationTask) -> FileOperationTask) {
        _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }

    private fun updateAndReturn(id: String, transform: (FileOperationTask) -> FileOperationTask): FileOperationTask? {
        var updated: FileOperationTask? = null
        _tasks.update { list ->
            list.map {
                if (it.id == id) {
                    transform(it).also { u -> updated = u }
                } else it
            }
        }
        return updated
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_ops),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.notification_channel_ops_desc)
                setShowBadge(false)
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun postNotification(id: Int, title: String, content: String, progress: Int, indeterminate: Boolean) {
        if (!canPostNotifications()) return
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle(title)
                .setContentText(content)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setProgress(100, progress, indeterminate)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun postCompletedNotification(id: Int, title: String, content: String) {
        if (!canPostNotifications()) return
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle(title)
                .setContentText(content)
                .setAutoCancel(true)
                .setOngoing(false)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
        }
    }

    private fun cancelNotification(id: Int) {
        try {
            NotificationManagerCompat.from(context).cancel(id)
        } catch (_: Exception) {
        }
    }

    companion object {
        const val CHANNEL_ID = "nexvault_file_ops"
    }
}
