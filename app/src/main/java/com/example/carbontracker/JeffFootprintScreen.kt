package com.example.carbontracker

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val FootprintGreen = Color(0xFF19634D)
private val FootprintInk = Color(0xFF142822)
private val FootprintMuted = Color(0xFF435E53)

private enum class FootprintPeriod(
    @param:StringRes val tabLabel: Int,
    @param:StringRes val description: Int,
    @param:StringRes val totalLabel: Int,
    val kg: String,
    val carPercent: Int,
    val transitPercent: Int,
    val foodPercent: Int
) {
    Day(R.string.jeff_period_day, R.string.jeff_shared_today, R.string.report_daily_usage, "18", 70, 7, 23),
    Week(R.string.jeff_period_week, R.string.jeff_shared_week, R.string.jeff_weekly_total, "98", 62, 12, 26),
    Month(R.string.jeff_period_month, R.string.jeff_shared_month, R.string.jeff_monthly_total, "547", 58, 16, 26)
}

private data class FootprintSource(@param:StringRes val label: Int, val color: Color, val percent: Int)

@Composable
internal fun JeffFootprintScreen(
    onBack: () -> Unit,
    onBackToRankings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var period by rememberSaveable { mutableStateOf(FootprintPeriod.Day) }

    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(
            title = stringResource(R.string.jeff_footprint_title),
            description = stringResource(period.description),
            onBack = onBack
        )
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FootprintPeriod.entries.forEach { option ->
                    val selected = period == option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (selected) FootprintGreen else Color(0xFFDBECE2))
                            .selectable(selected = selected, role = Role.Tab, onClick = { period = option })
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            stringResource(option.tabLabel),
                            color = if (selected) Color.White else FootprintGreen,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 116.dp)
                    .background(FootprintInk, RoundedCornerShape(18.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    stringResource(period.totalLabel),
                    color = Color(0xFFCEE57D),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(R.string.food_report_footprint, period.kg),
                    color = Color.White,
                    fontSize = 36.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            JeffSourceBreakdown(period)

            Button(
                onClick = onBackToRankings,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = FootprintGreen, contentColor = Color.White)
            ) {
                Text(stringResource(R.string.jeff_back_to_rankings), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun JeffSourceBreakdown(period: FootprintPeriod) {
    val sources = listOf(
        FootprintSource(R.string.report_source_car, FootprintGreen, period.carPercent),
        FootprintSource(R.string.report_source_transit, Color(0xFFD9A66D), period.transitPercent),
        FootprintSource(R.string.report_source_food, Color(0xFF90BD7D), period.foodPercent)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 223.dp)
            .background(Color.White, RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            stringResource(R.string.report_by_source),
            color = FootprintInk,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Row(Modifier.fillMaxWidth().height(13.dp)) {
            sources.forEach { source ->
                Box(
                    Modifier.weight(source.percent.toFloat()).fillMaxHeight()
                        .background(source.color, RoundedCornerShape(3.dp))
                )
            }
        }
        sources.forEach { source ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 28.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(Modifier.size(9.dp).background(source.color, RoundedCornerShape(3.dp)))
                Text(
                    stringResource(source.label),
                    modifier = Modifier.weight(1f),
                    color = FootprintInk,
                    fontSize = 16.sp
                )
                Text(
                    stringResource(R.string.report_percent, source.percent),
                    color = FootprintMuted,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
