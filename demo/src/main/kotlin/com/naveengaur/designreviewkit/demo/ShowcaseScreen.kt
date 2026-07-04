//
//  ShowcaseScreen.kt
//  DesignReviewKit Demo
//
//  Created by Naveen Gaur.
//

package com.naveengaur.designreviewkit.demo

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CenterFocusWeak
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.naveengaur.designreviewkit.integration.rememberInspectorTrigger

/**
 * Profile-card showcase: varied typography, spacing, dividers, and controls —
 * a playground for every inspector mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShowcaseScreen(onNavigate: (DemoScreen) -> Unit) {
    val triggerInspector = rememberInspectorTrigger()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Showcase") },
                actions = {
                    triggerInspector?.let { trigger ->
                        IconButton(onClick = trigger) {
                            Icon(
                                Icons.Outlined.CenterFocusWeak,
                                contentDescription = "Start design review",
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProfileCard()
            StatsCard()
            NavigationRow("Appearance settings") { onNavigate(DemoScreen.SETTINGS) }
            NavigationRow("Classic View screen") { onNavigate(DemoScreen.CLASSIC_VIEWS) }
        }
    }
}

@Composable
private fun ProfileCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF7C8CF8), Color(0xFFB388F5))),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("AM", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
                Column {
                    Text("Ava Martinez", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Senior Product Designer",
                        color = Color(0xFF0088FF),
                        fontSize = 15.sp,
                    )
                }
            }

            Text(
                "Crafting interfaces where every pixel earns its place. " +
                    "Believer in 8-point grids and honest shadows.",
                style = MaterialTheme.typography.bodyMedium,
            )

            // Non-default font family: typography mode reads "cursive" and the
            // demo token resolver maps it to "linkS".
            Text(
                "ava.design",
                fontFamily = FontFamily.Cursive,
                fontSize = 15.sp,
                color = Color(0xFF0088FF),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = {}, modifier = Modifier.weight(1f)) { Text("Follow") }
                OutlinedButton(onClick = {}, modifier = Modifier.weight(1f)) { Text("Message") }
            }
        }
    }
}

@Composable
private fun StatsCard() {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            Stat("128", "Shots", Modifier.weight(1f))
            VerticalDivider(modifier = Modifier.height(36.dp).align(Alignment.CenterVertically))
            Stat("4.2k", "Followers", Modifier.weight(1f))
            VerticalDivider(modifier = Modifier.height(36.dp).align(Alignment.CenterVertically))
            Stat("310", "Following", Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stat(value: String, label: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NavigationRow(title: String, onTap: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onTap)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
