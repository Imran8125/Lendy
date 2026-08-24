package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.LedgerEntryType
import com.example.data.model.LedgerHistoryEntry
import com.example.data.model.QuickStats
import com.example.ui.AppScreen
import com.example.ui.theme.BgCanvas
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.DueRed
import com.example.ui.theme.MicActive
import com.example.ui.theme.OnPrimary
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.SecondaryContainer
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceContainerHigh
import com.example.ui.theme.SurfaceLowest
import com.example.ui.theme.Tertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    shopName: String,
    quickStats: QuickStats,
    recentActivity: List<LedgerHistoryEntry>,
    onMicClick: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onActivityClick: (LedgerHistoryEntry) -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "homeMicPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "homePulse"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Lendy",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp,
                            color = OnSurface
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = { /* Shop info toggle */ },
                        modifier = Modifier.testTag("home_store_icon")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = "Store",
                            tint = Primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { onNavigate(AppScreen.Settings) },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = Primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceContainer
                ),
                modifier = Modifier.border(width = 2.dp, color = BorderHeavy)
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(BgCanvas),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Stats Strip (Bento-ish Grid)
            item {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Today's Sales (Full Width)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(14.dp))
                            .background(SurfaceLowest, RoundedCornerShape(14.dp))
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Column {
                            Text(
                                text = "TODAY'S SALES",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.8.sp,
                                color = OnSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "₹${String.format(Locale.ROOT, "%,.0f", quickStats.todaysSales)}",
                                fontSize = 34.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Primary
                            )
                        }
                    }

                    // 2-Column Split: Total Dues & Pending
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Total Dues Card
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(14.dp))
                                .background(SurfaceLowest, RoundedCornerShape(14.dp))
                                .padding(16.dp)
                        ) {
                            Column {
                                Text(
                                    text = "TOTAL DUES",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.6.sp,
                                    color = OnSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "₹${String.format(Locale.ROOT, "%,.0f", quickStats.totalOutstandingDues)}",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = DueRed
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .background(DueRed, RoundedCornerShape(2.dp))
                                )
                            }
                        }

                        // Pending Customers Count Card
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(14.dp))
                                .background(SurfaceLowest, RoundedCornerShape(14.dp))
                                .padding(16.dp)
                        ) {
                            Column {
                                Text(
                                    text = "PENDING",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 0.6.sp,
                                    color = OnSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "${quickStats.customersWithDuesCount}",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = SecondaryContainer
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .background(SecondaryContainer, RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
            }

            // 2. Main Action Area: Central Mic Button
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(110.dp)
                    ) {
                        // Outer animated pulse ring
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .scale(pulseScale)
                                .background(Color(0x332563EB), CircleShape)
                        )

                        // Main Button (w-24 h-24 / 96dp)
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .shadow(
                                    elevation = 8.dp,
                                    shape = CircleShape,
                                    spotColor = Primary
                                )
                                .border(width = 2.dp, color = BorderHeavy, shape = CircleShape)
                                .background(Primary, CircleShape)
                                .clickable { onMicClick() }
                                .testTag("primary_home_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = "Voice Record Sale",
                                tint = OnPrimary,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Tap to Record Sale",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = OnSurface,
                        fontSize = 18.sp
                    )
                }
            }

            // 3. Quick Actions Row (4 buttons)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Default.AddCircle,
                        label = "Add Sale",
                        iconTint = Primary,
                        onClick = { onNavigate(AppScreen.ManualTransaction) },
                        testTag = "quick_action_add_sale",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Default.Groups,
                        label = "Customers",
                        iconTint = OnSurfaceVariant,
                        onClick = { onNavigate(AppScreen.CustomersList) },
                        testTag = "quick_action_customers",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Default.Inventory2,
                        label = "Products",
                        iconTint = OnSurfaceVariant,
                        onClick = { onNavigate(AppScreen.ProductsList) },
                        testTag = "quick_action_products",
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Default.Search,
                        label = "Search",
                        iconTint = OnSurfaceVariant,
                        onClick = { onNavigate(AppScreen.QuerySearch) },
                        testTag = "quick_action_search",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. Recent Activity Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Activity",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = OnSurface
                    )
                }
            }

            // 5. Recent Activity List
            if (recentActivity.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                            .background(SurfaceLowest, RoundedCornerShape(12.dp))
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "No transactions yet",
                                fontWeight = FontWeight.Bold,
                                color = OnSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Tap the blue mic button to record your first sale!",
                                fontSize = 13.sp,
                                color = OnSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(recentActivity.take(8)) { entry ->
                    ActivityCardItem(entry = entry, onClick = { onActivityClick(entry) })
                }
            }

            item {
                Spacer(modifier = Modifier.height(60.dp))
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(10.dp))
            .background(SurfaceContainer, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .testTag(testTag)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = OnSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ActivityCardItem(
    entry: LedgerHistoryEntry,
    onClick: () -> Unit
) {
    val relativeTime = formatRelativeTime(entry.timestamp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(10.dp))
            .background(SurfaceLowest, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .testTag("activity_item_${entry.id}")
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = entry.customerName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = OnSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = relativeTime,
                    fontSize = 13.sp,
                    color = OnSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                if (entry.type == LedgerEntryType.SALE) {
                    if (entry.dueAmount > 0.01) {
                        Text(
                            text = "₹${String.format(Locale.ROOT, "%.0f", entry.dueAmount)} Due",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = DueRed
                        )
                    } else {
                        Text(
                            text = "₹${String.format(Locale.ROOT, "%.0f", entry.totalAmount)} Paid",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Tertiary
                        )
                    }
                } else {
                    Text(
                        text = "₹${String.format(Locale.ROOT, "%.0f", entry.paidAmount)} Paid",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = Tertiary
                    )
                }
            }
        }
    }
}

private fun formatRelativeTime(timestamp: Long): String {
    val now = System.currentTimeMillis()
    val diff = (now - timestamp).coerceAtLeast(0)
    val mins = diff / (1000 * 60)
    val hours = diff / (1000 * 60 * 60)
    val days = diff / (1000 * 60 * 60 * 24)

    return when {
        mins < 5 -> "Just now"
        mins < 60 -> "$mins mins ago"
        hours < 24 -> "$hours hrs ago"
        days == 1L -> "Yesterday"
        days < 7 -> "$days days ago"
        else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(timestamp))
    }
}
