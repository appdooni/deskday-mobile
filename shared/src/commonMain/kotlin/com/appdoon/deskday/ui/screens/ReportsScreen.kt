package com.appdoon.deskday.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.appdoon.deskday.core.Dates
import com.appdoon.deskday.core.DurationFormat
import com.appdoon.deskday.core.LocationKind
import com.appdoon.deskday.core.minusMonths
import com.appdoon.deskday.core.minusWeeks
import com.appdoon.deskday.core.plusDays
import com.appdoon.deskday.core.plusMonths
import com.appdoon.deskday.ui.AppViewModel
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

private enum class ReportRange(val label: String) {
    THIS_WEEK("This week"),
    LAST_WEEK("Last week"),
    THIS_MONTH("This month"),
    LAST_MONTH("Last month");

    fun bounds(today: LocalDate): Pair<LocalDate, LocalDate> {
        val monday = Dates.previousOrSameMonday(today)
        return when (this) {
            THIS_WEEK -> monday to monday.plusDays(7)
            LAST_WEEK -> monday.minusWeeks(1) to monday
            THIS_MONTH -> Dates.firstOfMonth(today) to Dates.firstOfMonth(today).plusMonths(1)
            LAST_MONTH -> {
                val first = Dates.firstOfMonth(today).minusMonths(1)
                first to first.plusMonths(1)
            }
        }
    }
}

@Composable
fun ReportsScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    var range by remember { mutableStateOf(ReportRange.THIS_WEEK) }
    val today = remember { Clock.System.todayIn(TimeZone.currentSystemDefault()) }
    val (start, end) = range.bounds(today)
    val report = remember(range) { viewModel.buildReport(start, end) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportRange.entries.forEach { r ->
                    FilterChip(
                        selected = range == r,
                        onClick = { range = r },
                        label = { Text(r.label) },
                    )
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(report.periodLabel, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${report.officeDayCount} office day${if (report.officeDayCount == 1) "" else "s"} " +
                            "of ${report.workingDayCount} working days",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    report.complianceLine?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { viewModel.shareCsv(start, end, excelFriendly = false) }) {
                    Text("Export CSV")
                }
                OutlinedButton(onClick = { viewModel.shareCsv(start, end, excelFriendly = true) }) {
                    Text("Excel CSV")
                }
            }
        }

        items(report.rows) { row ->
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            Dates.weekdayMonthDay(row.date),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            row.attendance.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        val office = row.seconds(LocationKind.OFFICE, report.locations)
                        val total = row.byLocation.values.sum() + row.unknownSeconds
                        Text(
                            DurationFormat.hm(total),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (office > 0) {
                            Text(
                                "office ${DurationFormat.hm(office)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                HorizontalDivider()
            }
        }
    }
}
