package com.bluestreams.music.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.bluestreams.music.R
import com.bluestreams.music.ui.components.AppBackground
import com.bluestreams.music.ui.components.GlassSurface
import com.bluestreams.music.ui.components.GradientPillButton
import com.bluestreams.music.ui.theme.BluePrimary
import com.bluestreams.music.ui.theme.BlueTertiary
import com.bluestreams.music.ui.theme.CardBorder
import com.bluestreams.music.ui.theme.Error
import com.bluestreams.music.ui.theme.GradientEnd
import com.bluestreams.music.ui.theme.GradientStart
import com.bluestreams.music.ui.theme.Surface
import com.bluestreams.music.ui.theme.TextMuted
import com.bluestreams.music.ui.theme.TextSecondary
import com.bluestreams.music.ui.viewmodel.LoginUiState
import com.bluestreams.music.ui.viewmodel.LoginViewModel

@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    initialUsername: String = "",
    initialPassword: String = "",
    autoLogin: Boolean = false,
    onLoginSuccess: (String) -> Unit
) {
    var username by remember { mutableStateOf(initialUsername) }
    var password by remember { mutableStateOf(initialPassword) }
    var showPassword by remember { mutableStateOf(false) }

    val uiState = viewModel.uiState

    val state by uiState.collectAsState()
    LaunchedEffect(state) {
        if (state is LoginUiState.Success) {
            onLoginSuccess((state as LoginUiState.Success).username)
        }
    }

    AutoLoginEffect(
        viewModel = viewModel,
        username = username,
        password = password,
        autoLogin = autoLogin
    )

    AppBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                GradientStart.copy(alpha = 0.85f),
                                GradientEnd.copy(alpha = 0.85f)
                            )
                        ),
                        RoundedCornerShape(32.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "BlueStreams logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(92.dp)
                        .background(Color.Black.copy(alpha = 0.2f), RoundedCornerShape(28.dp))
                )
            }

            Spacer(Modifier.height(22.dp))

            Text(
                text = "BlueStreams",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )

            Text(
                text = "Your music. Your blue hour.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )

            Spacer(Modifier.height(30.dp))

            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Welcome back",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = CardBorder,
                            cursorColor = BlueTertiary,
                            focusedLabelColor = BluePrimary,
                            unfocusedContainerColor = Surface.copy(alpha = 0.6f),
                            focusedContainerColor = Surface.copy(alpha = 0.75f)
                        )
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) {
                                        Icons.Filled.VisibilityOff
                                    } else {
                                        Icons.Filled.Visibility
                                    },
                                    contentDescription = if (showPassword) {
                                        "Hide password"
                                    } else {
                                        "Show password"
                                    },
                                    tint = TextSecondary
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = CardBorder,
                            cursorColor = BlueTertiary,
                            focusedLabelColor = BluePrimary,
                            unfocusedContainerColor = Surface.copy(alpha = 0.6f),
                            focusedContainerColor = Surface.copy(alpha = 0.75f)
                        )
                    )

                    val isLoading = uiState.value is LoginUiState.Loading

                    GradientPillButton(
                        onClick = { viewModel.login(username, password) },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Text(
                                text = "Log in",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    val error = uiState.value as? LoginUiState.Error
                    if (error != null) {
                        Text(
                            text = error.message,
                            color = Error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "Private library · secure session",
                style = MaterialTheme.typography.labelMedium,
                color = TextMuted
            )
        }
    }
}

@Composable
private fun AutoLoginEffect(
    viewModel: LoginViewModel,
    username: String,
    password: String,
    autoLogin: Boolean
) {
    LaunchedEffect(Unit) {
        if (autoLogin && username.isNotBlank() && password.isNotBlank()) {
            viewModel.login(username, password)
        }
    }
}
