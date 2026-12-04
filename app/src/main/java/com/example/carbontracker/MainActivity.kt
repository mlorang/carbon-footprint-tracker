package com.example.carbontracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.carbontracker.ui.theme.CarbonTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(0, 0),
            navigationBarStyle = SystemBarStyle.light(0, 0)
        )
        setContent {
            CarbonTrackerTheme {
                HomeScreen()
            }
        }
    }
}

private enum class HomeTab(val label: String, val icon: Int) {
    Home("Home", R.drawable.ic_tab_home),
    Scan("Scan", R.drawable.ic_tab_scan),
    Report("Report", R.drawable.ic_tab_report),
    Ranks("Ranks", R.drawable.ic_tab_ranks)
}

private const val SAMPLE_FOOTPRINT_KG = 26

@Composable
private fun HomeScreen() {
    var selectedTab by rememberSaveable { mutableStateOf(HomeTab.Home) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color(0xFFF2F7F3),
        bottomBar = {
            HomeBottomBar(selectedTab = selectedTab, onTabSelected = { selectedTab = it })
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            HomeHeader()
            FootprintSection(
                footprintKg = SAMPLE_FOOTPRINT_KG,
                onScanFood = {},
                onLogTrip = {},
                modifier = Modifier.padding(start = 16.dp, top = 6.dp, end = 16.dp)
            )
        }
    }
}

@Composable
private fun FootprintSection(
    footprintKg: Int,
    onScanFood: () -> Unit,
    onLogTrip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val green = Color(0xFF17654F)

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            modifier = Modifier.fillMaxWidth().heightIn(min = 116.dp),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF132B26))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "YOUR FOOTPRINT TODAY",
                    color = Color(0xFFCEE57D),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$footprintKg kg CO₂e",
                    color = Color.White,
                    fontSize = 36.sp,
                    lineHeight = 44.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onScanFood,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = green,
                    contentColor = Color.White
                )
            ) {
                Text("Scan food", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = onLogTrip,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFDBECE2),
                    contentColor = green
                )
            ) {
                Text("Log trip", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun HomeBottomBar(selectedTab: HomeTab, onTabSelected: (HomeTab) -> Unit) {
    val green = Color(0xFF17654F)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .safeDrawingPadding()
    ) {
        HorizontalDivider(color = Color(0xFFD8E5DC))
        Row(modifier = Modifier.fillMaxWidth().selectableGroup()) {
            HomeTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onTabSelected(tab) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(0.42f)
                                .height(3.dp)
                                .background(green, RoundedCornerShape(2.dp))
                        )
                    }
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            painter = painterResource(tab.icon),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            tint = green
                        )
                        Text(
                            text = tab.label,
                            color = green,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HomeHeader(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "CARBON TRACKER",
            color = Color(0xFF17654F),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Home",
            color = Color(0xFF142822),
            fontSize = 28.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Scan food, log a trip, or check your footprint.",
            color = Color(0xFF435E53),
            fontSize = 13.sp
        )
    }
}

@Preview
@Composable
fun HomeScreenPreview() {
    CarbonTrackerTheme {
        HomeScreen()
    }
}
