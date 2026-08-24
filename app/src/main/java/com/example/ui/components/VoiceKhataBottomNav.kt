package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.AppScreen
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.OnPrimary
import com.example.ui.theme.OnPrimaryContainer
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.PrimaryContainer
import com.example.ui.theme.SurfaceLowest

@Composable
fun VoiceKhataBottomNav(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit,
    onMicClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(78.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 1. Navigation Bar Surface with top border
        Surface(
            color = SurfaceLowest,
            shadowElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .border(width = 2.dp, color = BorderHeavy)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                    .height(62.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Home
                NavItem(
                    icon = Icons.Default.Home,
                    label = "HOME",
                    isSelected = currentScreen is AppScreen.Home,
                    onClick = { onNavigate(AppScreen.Home) },
                    testTag = "bottom_nav_home"
                )

                // 2. Customers
                NavItem(
                    icon = Icons.Default.Groups,
                    label = "CUSTOMERS",
                    isSelected = currentScreen is AppScreen.CustomersList,
                    onClick = { onNavigate(AppScreen.CustomersList) },
                    testTag = "bottom_nav_customers"
                )

                // Central space placeholder for the floating Mic button
                Spacer(modifier = Modifier.size(60.dp))

                // 4. Products
                NavItem(
                    icon = Icons.Default.Inventory2,
                    label = "PRODUCTS",
                    isSelected = currentScreen is AppScreen.ProductsList,
                    onClick = { onNavigate(AppScreen.ProductsList) },
                    testTag = "bottom_nav_products"
                )

                // 5. Search
                NavItem(
                    icon = Icons.Default.Search,
                    label = "SEARCH",
                    isSelected = currentScreen is AppScreen.QuerySearch,
                    onClick = { onNavigate(AppScreen.QuerySearch) },
                    testTag = "bottom_nav_search"
                )
            }
        }

        // 2. Floating Pop-Out Mic Action Button (Perfect Circle on top of the bar)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .size(58.dp)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    spotColor = Primary
                )
                .border(width = 2.5.dp, color = BorderHeavy, shape = CircleShape)
                .background(Primary, CircleShape)
                .clickable { onMicClick() }
                .testTag("bottom_nav_mic"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = "Voice Record",
                tint = OnPrimary,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun NavItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val containerColor = if (isSelected) PrimaryContainer else Color.Transparent
    val contentColor = if (isSelected) OnPrimaryContainer else OnSurfaceVariant

    Box(
        modifier = Modifier
            .background(containerColor, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(testTag)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 0.5.sp,
                color = contentColor
            )
        }
    }
}
