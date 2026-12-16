package com.linkup.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.linkup.app.ui.components.SleekBadge
import com.linkup.app.ui.components.SleekPrimaryButton
import com.linkup.app.ui.components.SleekTextField
import com.linkup.app.ui.components.sleekCard
import com.linkup.app.ui.theme.LinkUpIcons
import com.linkup.app.ui.theme.LinkUpTheme

@Composable
fun QuickAuthScreen(
    isLoading: Boolean,
    error: String?,
    t: (String, String) -> String,
    onSignIn: (String, String) -> Unit
) {
    val colors = LinkUpTheme.colors
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bg)
    ) {
        // Subtle ambient aurora glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            colors.accentTeal.copy(alpha = if (colors.isDark) 0.12f else 0.08f),
                            Color.Transparent
                        ),
                        radius = 900f
                    )
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(24.dp)
                .fillMaxWidth()
                .sleekCard(
                    shape = RoundedCornerShape(28.dp),
                    containerColor = colors.surfaceElevated,
                    accentGlow = colors.accentTeal
                )
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.accentTeal.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LinkUpIcons.Sparkles,
                        contentDescription = null,
                        tint = colors.accentTeal,
                        modifier = Modifier.size(22.dp)
                    )
                }
                SleekBadge(text = "CAMPUS HUB", accent = colors.accentTeal)
            }

            Column {
                Text(
                    text = "LinkUp",
                    color = colors.textPrimary,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Serif
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Sign in to sync your books, exams & study squad.",
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }

            Spacer(Modifier.height(4.dp))

            SleekTextField(
                value = email,
                onValueChange = { email = it },
                placeholder = t("auth_email_address", "Email address"),
                leadingIcon = LinkUpIcons.User,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
            )

            SleekTextField(
                value = password,
                onValueChange = { password = it },
                placeholder = t("auth_password", "Password"),
                leadingIcon = LinkUpIcons.Lock,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
            )

            if (!error.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.liveRed.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 9.dp)
                ) {
                    Text(
                        text = error,
                        color = colors.liveRed,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            SleekPrimaryButton(
                text = t("auth_sign_in", "Sign In"),
                onClick = { onSignIn(email, password) },
                enabled = !isLoading,
                isLoading = isLoading,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            )
        }
    }
}