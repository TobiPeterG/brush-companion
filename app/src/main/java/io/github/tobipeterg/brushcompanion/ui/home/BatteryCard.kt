package io.github.tobipeterg.brushcompanion.ui.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.tobipeterg.brushcompanion.R
import io.github.tobipeterg.brushcompanion.data.BatteryForecast
import io.github.tobipeterg.brushcompanion.ui.widgets.AppCard
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
internal fun BatteryCard(forecast: BatteryForecast) {
    val level = forecast.level ?: return
    AppCard {
        Text(
            stringResource(R.string.battery_title),
            style = MaterialTheme.typography.titleSmall,
        )
        if (forecast.fromHistory) {
            Text(
                stringResource(R.string.stale_from_last_session),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            stringResource(R.string.battery_percent, level),
            fontSize = 22.sp,
            modifier = Modifier.padding(top = 2.dp),
        )
        LinearProgressIndicator(
            progress = { (level / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        )
        val drain = forecast.drainPerDay
        if (drain != null && forecast.daysUntilCharge != null) {
            val days = forecast.daysUntilCharge
            val whenText = forecast.chargeBy?.let { ts ->
                DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                    .withZone(ZoneId.systemDefault())
                    .format(Instant.ofEpochMilli(ts))
            }
            Text(
                stringResource(
                    R.string.battery_forecast,
                    whenText ?: "—",
                    drain,
                ),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
            if (days < 2.0) {
                Text(
                    stringResource(R.string.battery_charge_soon),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        } else {
            Text(
                stringResource(R.string.battery_forecast_none),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}
