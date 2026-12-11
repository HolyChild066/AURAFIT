package com.aurafit.app.ui.onboarding

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.aurafit.app.AppContainer
import com.aurafit.app.data.database.entities.EquipmentType
import com.aurafit.app.data.preferences.AppSettings
import com.aurafit.app.data.repository.AuthResult
import com.aurafit.app.data.repository.OnboardingProfileData
import com.aurafit.app.ui.components.AuraBrandLogo
import com.aurafit.app.ui.components.AuraCard
import com.aurafit.app.ui.components.AuraFilterChip
import com.aurafit.app.ui.components.MuscleBadge
import com.aurafit.app.ui.theme.AuraError
import com.aurafit.app.ui.theme.AuraOutlineVariant
import com.aurafit.app.ui.theme.AuraPrimary
import com.aurafit.app.ui.theme.AuraSurfaceContainer
import com.aurafit.app.ui.theme.AuraSurfaceContainerHigh
import com.aurafit.app.ui.theme.AuraTertiary
import com.aurafit.app.ui.theme.AuraWarning
import kotlinx.coroutines.launch

@Composable
fun WelcomeScreen(
    container: AppContainer,
    onCreateAccount: () -> Unit,
    onSignIn: () -> Unit,
    onSocialAuthSuccess: (needsOnboarding: Boolean) -> Unit,
    onContinueGuest: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var activeSocialProvider by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AuraSurfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    AuraBrandLogo(size = 44.dp)
                }
                Column {
                    Text("AuraFit", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("AI Fitness Companion", style = MaterialTheme.typography.labelMedium, color = AuraPrimary)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Plan your workouts.\nTrain consistently.\nTrack real progress.",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PillarRow(
                    icon = Icons.Default.CalendarMonth,
                    title = "Plan",
                    subtitle = "6,554 exercises, custom routines, weekly schedule & Gemini AI / Offline plans."
                )
                PillarRow(
                    icon = Icons.Default.FitnessCenter,
                    title = "Train",
                    subtitle = "Guided sessions, lock-screen rest timer, plate calculator & offline set logging."
                )
                PillarRow(
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    title = "Progress",
                    subtitle = "Double progression, PR detection, readiness score & consistency heatmap."
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            SocialProviderButtons(
                onAppleClick = { activeSocialProvider = "apple" },
                onGoogleClick = { activeSocialProvider = "google" }
            )
            Spacer(modifier = Modifier.height(10.dp))
            OrDivider()
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = onCreateAccount,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sign up with Email", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onSignIn) {
                    Text("Sign In with Email", color = AuraPrimary)
                }
                TextButton(onClick = {
                    scope.launch {
                        container.authRepository.continueAsGuest()
                        onContinueGuest()
                    }
                }) {
                    Text("Guest Demo", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    activeSocialProvider?.let { provider ->
        SocialSignInBottomSheet(
            container = container,
            provider = provider,
            onDismiss = { activeSocialProvider = null },
            onSuccess = { needsOnboarding ->
                activeSocialProvider = null
                onSocialAuthSuccess(needsOnboarding)
            }
        )
    }
}

@Composable
private fun SocialProviderButtons(
    onAppleClick: () -> Unit,
    onGoogleClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Apple HIG high-contrast white button on dark UI
        Button(
            onClick = onAppleClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = Color.Black
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("  Continue with Apple", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }

        // Google dark outlined button
        OutlinedButton(
            onClick = onGoogleClick,
            border = BorderStroke(1.dp, AuraOutlineVariant),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = AuraSurfaceContainerHigh,
                contentColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("G  Continue with Google", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun OrDivider() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = AuraOutlineVariant.copy(alpha = 0.45f))
        Text("OR", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider(modifier = Modifier.weight(1f), color = AuraOutlineVariant.copy(alpha = 0.45f))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SocialSignInBottomSheet(
    container: AppContainer,
    provider: String,
    onDismiss: () -> Unit,
    onSuccess: (needsOnboarding: Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())
    val isOnline by container.connectivityObserver.isOnline.collectAsState()

    val isApple = provider.equals("apple", ignoreCase = true)
    val label = if (isApple) "Apple" else "Google"
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(if (isApple) "athlete@privaterelay.appleid.com" else "") }
    var hideEmail by remember { mutableStateOf(isApple) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = AuraSurfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Continue with $label",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isOnline && settings.isSupabaseOAuthReady) {
                    "Authenticate with $label via Supabase OAuth, or continue locally for offline access."
                } else {
                    "Sign in seamlessly with your $label identity (stored privately on device for instant online & offline access)."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            errorMsg?.let { msg ->
                Text(msg, style = MaterialTheme.typography.bodySmall, color = AuraError)
            }

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMsg = null },
                label = { Text("Display Name") },
                placeholder = { Text("e.g. Alex Rivera") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMsg = null },
                label = { Text(if (isApple) "Apple ID Email" else "Google Email") },
                placeholder = { Text(if (isApple) "name@icloud.com" else "name@gmail.com") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )

            if (isApple) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Hide My Email (Relay)", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text("Keep your personal address private", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = hideEmail,
                        onCheckedChange = { on ->
                            hideEmail = on
                            if (on && !email.contains("privaterelay")) {
                                email = "athlete@privaterelay.appleid.com"
                            } else if (!on && email.contains("privaterelay")) {
                                email = ""
                            }
                        }
                    )
                }
            }

            if (isOnline && settings.isSupabaseOAuthReady) {
                OutlinedButton(
                    onClick = {
                        val oauthUrl = "${settings.supabaseUrl.trimEnd('/')}/auth/v1/authorize?provider=$provider&redirect_to=aurafit://auth-callback"
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(oauthUrl))) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Open Live $label OAuth Browser")
                }
            }

            Button(
                onClick = {
                    scope.launch {
                        when (val res = container.authRepository.signInWithSocialProvider(provider, fullName, email)) {
                            is AuthResult.Success -> onSuccess(!res.account.hasCompletedOnboarding)
                            is AuthResult.Error -> errorMsg = res.message
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Continue with $label", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PillarRow(icon: ImageVector, title: String, subtitle: String) {
    AuraCard(containerColor = AuraSurfaceContainerHigh) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AuraPrimary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun LoginScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onGoToRegister: () -> Unit,
    onForgotPassword: () -> Unit,
    onLoginSuccess: (needsOnboarding: Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activeSocialProvider by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                AuraBrandLogo(size = 30.dp)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Sign In", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text("Welcome back", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Sign in with your Email, Apple, or Google account.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        errorMsg?.let { msg ->
            item {
                AuraCard(
                    containerColor = AuraError.copy(alpha = 0.14f),
                    borderColor = AuraError.copy(alpha = 0.5f)
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = AuraError)
                }
            }
        }

        item {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMsg = null },
                label = { Text("Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMsg = null },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onForgotPassword) {
                    Text("Forgot password?", color = AuraPrimary)
                }
            }
        }
        item {
            Button(
                onClick = {
                    scope.launch {
                        when (val res = container.authRepository.login(email, password)) {
                            is AuthResult.Success -> onLoginSuccess(!res.account.hasCompletedOnboarding)
                            is AuthResult.Error -> errorMsg = res.message
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Sign In", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        }
        item {
            OrDivider()
            Spacer(modifier = Modifier.height(10.dp))
            SocialProviderButtons(
                onAppleClick = { activeSocialProvider = "apple" },
                onGoogleClick = { activeSocialProvider = "google" }
            )
            Spacer(modifier = Modifier.height(6.dp))
            TextButton(onClick = onGoToRegister, modifier = Modifier.fillMaxWidth()) {
                Text("Don't have an account? Create one", color = AuraPrimary)
            }
        }
    }

    activeSocialProvider?.let { provider ->
        SocialSignInBottomSheet(
            container = container,
            provider = provider,
            onDismiss = { activeSocialProvider = null },
            onSuccess = { needsOnboarding ->
                activeSocialProvider = null
                onLoginSuccess(needsOnboarding)
            }
        )
    }
}

@Composable
fun RegisterScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onGoToLogin: () -> Unit,
    onRegisterSuccess: (needsOnboarding: Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var activeSocialProvider by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                AuraBrandLogo(size = 30.dp)
                Spacer(modifier = Modifier.size(8.dp))
                Text("Create Account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text("Start your training profile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Sign up with Apple, Google, or Email. Works seamlessly online and offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            SocialProviderButtons(
                onAppleClick = { activeSocialProvider = "apple" },
                onGoogleClick = { activeSocialProvider = "google" }
            )
            Spacer(modifier = Modifier.height(6.dp))
            OrDivider()
        }

        errorMsg?.let { msg ->
            item {
                AuraCard(
                    containerColor = AuraError.copy(alpha = 0.14f),
                    borderColor = AuraError.copy(alpha = 0.5f)
                ) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = AuraError)
                }
            }
        }

        item {
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; errorMsg = null },
                label = { Text("Full Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMsg = null },
                label = { Text("Email Address") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; errorMsg = null },
                label = { Text("Password (min 6 chars)") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; errorMsg = null },
                label = { Text("Confirm Password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = {
                    scope.launch {
                        when (val res = container.authRepository.register(fullName, email, password, confirmPassword)) {
                            is AuthResult.Success -> onRegisterSuccess(true)
                            is AuthResult.Error -> errorMsg = res.message
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Create Account & Personalize", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = onGoToLogin, modifier = Modifier.fillMaxWidth()) {
                Text("Already have an account? Sign In", color = AuraPrimary)
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    activeSocialProvider?.let { provider ->
        SocialSignInBottomSheet(
            container = container,
            provider = provider,
            onDismiss = { activeSocialProvider = null },
            onSuccess = { needsOnboarding ->
                activeSocialProvider = null
                onRegisterSuccess(needsOnboarding)
            }
        )
    }
}

@Composable
fun ForgotPasswordScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onResetComplete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var successMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Reset Password", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.LockReset, contentDescription = null, tint = AuraPrimary, modifier = Modifier.size(28.dp))
                Text(
                    "Enter your account email and choose a new password.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        errorMsg?.let { msg ->
            item {
                AuraCard(containerColor = AuraError.copy(alpha = 0.14f), borderColor = AuraError.copy(alpha = 0.5f)) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = AuraError)
                }
            }
        }

        successMsg?.let { msg ->
            item {
                AuraCard(containerColor = AuraPrimary.copy(alpha = 0.14f), borderColor = AuraPrimary.copy(alpha = 0.5f)) {
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = AuraPrimary)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onResetComplete, modifier = Modifier.fillMaxWidth()) {
                        Text("Return to Sign In")
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = email,
                onValueChange = { email = it; errorMsg = null },
                label = { Text("Account Email") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = newPassword,
                onValueChange = { newPassword = it; errorMsg = null },
                label = { Text("New Password (min 6 chars)") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showPassword = !showPassword }) {
                        Icon(
                            if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = "Toggle password"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            OutlinedTextField(
                value = confirmPassword,
                onValueChange = { confirmPassword = it; errorMsg = null },
                label = { Text("Confirm New Password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            Button(
                onClick = {
                    scope.launch {
                        when (val res = container.authRepository.resetPassword(email, newPassword, confirmPassword)) {
                            is AuthResult.Success -> {
                                errorMsg = null
                                successMsg = "Password updated for ${res.account.email}. You can sign in now."
                            }
                            is AuthResult.Error -> errorMsg = res.message
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Update Password", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingFlowScreen(
    container: AppContainer,
    onComplete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val settings by container.settingsRepository.settingsFlow.collectAsState(initial = AppSettings())

    var step by remember { mutableIntStateOf(0) }
    var ageText by remember { mutableStateOf(settings.ageYears.toString()) }
    val ageInt = ageText.toIntOrNull()?.coerceIn(13, 99) ?: 22
    val isTeen = ageInt < 18

    var parqHeart by remember { mutableStateOf(false) }
    var parqChestPain by remember { mutableStateOf(false) }
    var parqDizziness by remember { mutableStateOf(false) }
    var parqJointIssue by remember { mutableStateOf(false) }
    val parqAnyFlag = parqHeart || parqChestPain || parqDizziness || parqJointIssue

    var goal by remember { mutableStateOf(settings.fitnessGoal) }
    var experience by remember { mutableStateOf(settings.experienceLevel) }
    var location by remember { mutableStateOf(settings.trainingLocation) }
    var daysPerWeek by remember { mutableIntStateOf(settings.preferredDaysPerWeek) }
    var durationMinutes by remember { mutableIntStateOf(settings.preferredDurationMinutes) }
    var equipment by remember { mutableStateOf(settings.availableEquipmentSet) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Step ${step + 1} of 3",
                    style = MaterialTheme.typography.labelLarge,
                    color = AuraPrimary
                )
                TextButton(onClick = {
                    scope.launch {
                        container.authRepository.completeOnboarding(
                            accountId = settings.loggedInAccountId,
                            profile = OnboardingProfileData(
                                ageYears = ageInt,
                                isTeenMode = isTeen,
                                parqCleared = !parqAnyFlag,
                                fitnessGoal = goal,
                                experienceLevel = experience,
                                trainingLocation = location,
                                availableEquipment = equipment.toList(),
                                daysPerWeek = daysPerWeek,
                                sessionDurationMinutes = durationMinutes
                            )
                        )
                        onComplete()
                    }
                }) {
                    Text("Skip")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (step + 1) / 3f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = AuraPrimary
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (step) {
                0 -> {
                    item {
                        Text("Age & Training Mode", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "AuraFit tailors volume and progression guardrails to your age bracket.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        AuraCard {
                            OutlinedTextField(
                                value = ageText,
                                onValueChange = { if (it.length <= 2) ageText = it.filter(Char::isDigit) },
                                label = { Text("Your Age (years)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            if (isTeen) {
                                MuscleBadge("TEEN SAFETY MODE ACTIVE", accent = AuraWarning)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Under 18 detected: AuraFit will emphasize technique, moderate rep ranges, and conservative volume increases.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                MuscleBadge("STANDARD ADULT TRAINING MODE", accent = AuraTertiary)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    "Full Double Progression, 1RM estimation, and customizable training splits enabled.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.HealthAndSafety, contentDescription = null, tint = AuraPrimary)
                            Text("PAR-Q+ Readiness Check", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "Quick pre-activity safety check. Toggle any that apply to you.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        AuraCard {
                            ParqToggleRow(
                                text = "Has a doctor ever said you have a heart condition or high blood pressure?",
                                checked = parqHeart,
                                onCheckedChange = { parqHeart = it }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ParqToggleRow(
                                text = "Do you feel pain in your chest at rest or during physical activity?",
                                checked = parqChestPain,
                                onCheckedChange = { parqChestPain = it }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ParqToggleRow(
                                text = "Do you lose balance due to dizziness or lose consciousness?",
                                checked = parqDizziness,
                                onCheckedChange = { parqDizziness = it }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            ParqToggleRow(
                                text = "Do you have a bone, joint, or soft-tissue issue that worsens with exercise?",
                                checked = parqJointIssue,
                                onCheckedChange = { parqJointIssue = it }
                            )
                        }
                    }
                    if (parqAnyFlag) {
                        item {
                            AuraCard(
                                containerColor = AuraWarning.copy(alpha = 0.14f),
                                borderColor = AuraWarning.copy(alpha = 0.5f)
                            ) {
                                Text("Safety Triage Notice", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = AuraWarning)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    "Because you answered Yes to one or more PAR-Q+ items, please consult a qualified healthcare professional before starting intense training. AuraFit does not provide medical advice or rehabilitation prescriptions.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        Text("Fitness Profile & Equipment", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "These defaults power your weekly planner and AI / Offline workout generator.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        AuraCard {
                            Text("Primary Goal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("Muscle Building", "Strength", "Endurance", "General Fitness").forEach { g ->
                                    AuraFilterChip(label = g, selected = goal == g, onClick = { goal = g })
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Experience Level", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("Beginner", "Intermediate", "Advanced").forEach { lvl ->
                                    AuraFilterChip(label = lvl, selected = experience == lvl, onClick = { experience = lvl })
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Location & Schedule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf("Gym", "Home").forEach { loc ->
                                    AuraFilterChip(label = loc, selected = location == loc, onClick = { location = loc })
                                }
                                listOf(2, 3, 4, 5, 6).forEach { d ->
                                    AuraFilterChip(label = "${d}d/wk", selected = daysPerWeek == d, onClick = { daysPerWeek = d })
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Session Duration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(30, 45, 60, 75).forEach { m ->
                                    AuraFilterChip(label = "$m min", selected = durationMinutes == m, onClick = { durationMinutes = m })
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Text("Available Equipment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                EquipmentType.entries.forEach { eq ->
                                    val on = equipment.contains(eq)
                                    AuraFilterChip(
                                        label = eq.label,
                                        selected = on,
                                        onClick = { equipment = if (on) equipment - eq else equipment + eq }
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(8.dp)) }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step-- },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Back")
                }
            }
            Button(
                onClick = {
                    if (step < 2) {
                        step++
                    } else {
                        scope.launch {
                            container.authRepository.completeOnboarding(
                                accountId = settings.loggedInAccountId,
                                profile = OnboardingProfileData(
                                    ageYears = ageInt,
                                    isTeenMode = isTeen,
                                    parqCleared = !parqAnyFlag,
                                    fitnessGoal = goal,
                                    experienceLevel = experience,
                                    trainingLocation = location,
                                    availableEquipment = equipment.toList().ifEmpty { listOf(EquipmentType.BODYWEIGHT) },
                                    daysPerWeek = daysPerWeek,
                                    sessionDurationMinutes = durationMinutes
                                )
                            )
                            onComplete()
                        }
                    }
                },
                modifier = Modifier
                    .weight(2f)
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = if (step < 2) "Continue" else "Finish & Enter AuraFit",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ParqToggleRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
