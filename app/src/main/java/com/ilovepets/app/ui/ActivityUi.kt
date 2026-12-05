package com.ilovepets.app.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.delay

internal fun localTime(timestamp: Long) = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault())

internal fun Long.formattedDateTime(): String =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT).format(localTime(this))

internal fun Long.formattedTime(): String = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).format(localTime(this))

@Composable
internal fun activityClock(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(15_000)
            value = System.currentTimeMillis()
        }
    }
    return now
}

@Composable
internal fun ActivityPage(onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 550.dp).fillMaxWidth().imePadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(15.dp),
            content = {
                BackButton(onBack)
                content()
            },
        )
    }
}

@Composable
internal fun ActivityTitle(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Quiet)
    }
}

@Composable
internal fun ActivityDateTime(timestamp: Long, future: Boolean, onChange: (Long) -> Unit, enabled: Boolean) {
    val context = LocalContext.current
    val time = localTime(timestamp)
    val dateLabel = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).format(time)
    val timeLabel = timestamp.formattedTime()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.weight(1f)) {
            Text("Date", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(
                enabled = enabled, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val now = LocalDate.now(time.zone)
                    val picker = DatePickerDialog(
                        context,
                        { _, year, month, day ->
                            val newDate = LocalDate.of(year, month + 1, day)
                            onChange(newDate.atTime(time.toLocalTime()).atZone(time.zone).toInstant().toEpochMilli())
                        },
                        time.year, time.monthValue - 1, time.dayOfMonth,
                    )
                    if (future) {
                        picker.datePicker.minDate = now.atStartOfDay(time.zone).toInstant().toEpochMilli()
                        picker.datePicker.maxDate = now.plusDays(365).atStartOfDay(time.zone).toInstant().toEpochMilli()
                    } else {
                        picker.datePicker.maxDate = now.atStartOfDay(time.zone).toInstant().toEpochMilli()
                    }
                    picker.show()
                },
            ) { Text(dateLabel) }
        }
        Column(Modifier.weight(1f)) {
            Text("Time", style = MaterialTheme.typography.labelLarge)
            OutlinedButton(
                enabled = enabled, modifier = Modifier.fillMaxWidth(),
                onClick = {
                    TimePickerDialog(
                        context,
                        { _, hour, minute ->
                            onChange(time.withHour(hour).withMinute(minute).withSecond(0).withNano(0).toInstant().toEpochMilli())
                        },
                        time.hour, time.minute, DateFormat.is24HourFormat(context),
                    ).show()
                },
            ) { Text(timeLabel) }
        }
    }
}
