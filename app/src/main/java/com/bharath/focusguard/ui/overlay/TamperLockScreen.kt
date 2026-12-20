package com.bharath.focusguard.ui.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bharath.focusguard.ui.theme.FgColor
import com.bharath.focusguard.ui.theme.KatonThemeState

@Composable
fun TamperLockScreen(onOpenSettings: () -> Unit) {
    OverlayScaffold {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    brush = Brush.radialGradient(
                        listOf(FgColor.Yellow.copy(alpha = 0.35f), FgColor.Yellow.copy(alpha = 0.05f))
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("⚠️", fontSize = 28.sp)
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = "Protection Paused",
            color = FgColor.Ink,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(6.dp))

        Text(
            text = "Accessibility or overlay permission was turned off. Re-enable both so your focus shields remain active.",
            color = FgColor.Slate,
            style = MaterialTheme.typography.bodyMedium
        )

        Spacer(Modifier.height(20.dp))

        Button(
            onClick = onOpenSettings,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = FgColor.Lock,
                contentColor = KatonThemeState.colors.onOrange
            )
        ) {
            Text("Open Settings & Restore Shield", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }
    }
}
