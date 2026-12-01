package com.hotaro.mascot.ui

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hotaro.mascot.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomisationScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("strict_clock_prefs", Context.MODE_PRIVATE)
    
    var useKeyboardTimeInput by remember { 
        mutableStateOf(prefs.getBoolean("use_keyboard_time_input", false)) 
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets.systemBars.only(androidx.compose.foundation.layout.WindowInsetsSides.Horizontal + androidx.compose.foundation.layout.WindowInsetsSides.Top),
        topBar = {
            TopAppBar(
                title = { Text("Customisation", fontWeight = FontWeight.Bold, color = onSurfaceDark, fontSize = 20.sp) },
                navigationIcon = {
                    Surface(
                        shape = CircleShape,
                        color = primaryContainerDark,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp).size(40.dp)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.fillMaxSize()) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = onPrimaryContainerDark, modifier = Modifier.size(24.dp))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = backgroundDark)
            )
        },
        containerColor = backgroundDark
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(24.dp))
            
            var predictiveBack by remember { 
                mutableStateOf(prefs.getBoolean("predictive_back_enabled", true)) 
            }
            
            SettingsRowSwitch(
                icon = Icons.Outlined.Keyboard,
                title = "Keyboard Time Input",
                subtitle = "Use keyboard instead of clock dial for setting time",
                checked = useKeyboardTimeInput,
                onCheckedChange = { 
                    useKeyboardTimeInput = it
                    prefs.edit().putBoolean("use_keyboard_time_input", it).apply()
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            SettingsRowSwitch(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                title = "Predictive Back Gesture",
                subtitle = "Animate app shrinking before exiting",
                checked = predictiveBack,
                onCheckedChange = { 
                    predictiveBack = it
                    prefs.edit().putBoolean("predictive_back_enabled", it).apply()
                }
            )

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "Navigation Bar Style",
                color = primaryDark,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 8.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))

            val currentNavBarStyle by ThemeManager.navBarStyle.collectAsState()
            val navOptions = listOf(
                Triple("Floating Navbar", NavBarStyle.FLOATING, "Modern floating pill navigation bar (Default)"),
                Triple("Mascot Classic Pill", NavBarStyle.DEFAULT, "Original sliding pill navigation bar"),
                Triple("Glass Navigation", NavBarStyle.GLASS, "Liquid glass floating navigation bar"),
                Triple("Classic Sticky Navbar", NavBarStyle.CLASSIC, "Traditional bottom docked navigation bar")
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                navOptions.forEach { (title, style, subtitle) ->
                    val isSelected = currentNavBarStyle == style
                    Surface(
                        onClick = { ThemeManager.setNavBarStyle(context, style) },
                        shape = RoundedCornerShape(18.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else surfaceContainerHighDark,
                        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else onSurfaceDark,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = subtitle,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else onSurfaceVariantDark,
                                    fontSize = 13.sp
                                )
                            }
                            if (isSelected) {
                                Spacer(modifier = Modifier.width(12.dp))
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}
