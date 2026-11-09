package com.bluestreams.music.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bluestreams.music.data.model.AdminUser
import com.bluestreams.music.ui.components.AppBackground
import com.bluestreams.music.ui.components.GlassSurface
import com.bluestreams.music.ui.components.GradientPillButton
import com.bluestreams.music.ui.components.SectionHeader
import com.bluestreams.music.ui.components.SoftPill
import com.bluestreams.music.ui.theme.BluePrimary
import com.bluestreams.music.ui.theme.BlueSecondary
import com.bluestreams.music.ui.theme.BlueTertiary
import com.bluestreams.music.ui.theme.CardBorder
import com.bluestreams.music.ui.theme.Error
import com.bluestreams.music.ui.theme.Success
import com.bluestreams.music.ui.theme.Surface
import com.bluestreams.music.ui.theme.TextMuted
import com.bluestreams.music.ui.theme.TextSecondary
import com.bluestreams.music.ui.viewmodel.AdminUsersViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminUsersScreen(
    viewModel: AdminUsersViewModel,
    onClose: () -> Unit
) {
    val loading by viewModel.loading.collectAsState()
    val users by viewModel.users.collectAsState()
    val creating by viewModel.creating.collectAsState()
    val deletingId by viewModel.deletingId.collectAsState()
    val message by viewModel.message.collectAsState()
    val error by viewModel.error.collectAsState()

    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("USER") }
    var showPassword by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var userToDelete by remember { mutableStateOf<AdminUser?>(null) }

    LaunchedEffect(Unit) {
        viewModel.loadUsers()
    }

    AppBackground {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Manage users",
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Admin only",
                                color = TextMuted,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onClose) {
                            Icon(
                                imageVector =
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.loadUsers() }) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh",
                                tint = Color.White
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White
                    )
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 40.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    GlassSurface(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Create user",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "Passwords are hashed on the server. Every new user gets a default profile automatically.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
                            )

                            AuthField(
                                value = username,
                                onValueChange = { username = it },
                                label = "Username",
                                placeholder = "jdoe"
                            )

                            Spacer(Modifier.height(10.dp))

                            AuthField(
                                value = email,
                                onValueChange = { email = it },
                                label = "Email (optional)",
                                placeholder = "jdoe@example.com",
                                keyboardType = KeyboardType.Email
                            )

                            Spacer(Modifier.height(10.dp))

                            AuthField(
                                value = password,
                                onValueChange = { password = it },
                                label = "Password",
                                placeholder = "••••••••",
                                keyboardType = KeyboardType.Password,
                                visualTransformation = if (showPassword) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            showPassword = !showPassword
                                        }
                                    ) {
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
                                }
                            )

                            Spacer(Modifier.height(12.dp))

                            Text(
                                text = "Role",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )

                            Spacer(Modifier.height(6.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SoftPill(
                                    text = "User",
                                    selected = role == "USER",
                                    onClick = { role = "USER" }
                                )
                                SoftPill(
                                    text = "Admin",
                                    selected = role == "ADMIN",
                                    onClick = { role = "ADMIN" }
                                )
                            }

                            Spacer(Modifier.height(14.dp))

                            GradientPillButton(
                                onClick = {
                                    viewModel.createUser(
                                        username = username,
                                        email = email,
                                        password = password,
                                        role = role
                                    )
                                },
                                enabled = !creating &&
                                    username.isNotBlank() &&
                                    password.isNotBlank(),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (creating) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = "Create user",
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                message?.let {
                    item {
                        GlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = it,
                                color = Success,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                error?.let {
                    item {
                        GlassSurface(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = it,
                                color = Error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Users",
                        subtitle = "${users.size} accounts",
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                item {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search users...") },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BluePrimary,
                            unfocusedBorderColor = CardBorder,
                            focusedContainerColor = Surface.copy(alpha = 0.75f),
                            unfocusedContainerColor = Surface.copy(alpha = 0.75f),
                            cursorColor = BlueTertiary
                        )
                    )
                }

                val term = search.trim().lowercase()
                val filtered = if (term.isBlank()) {
                    users
                } else {
                    users.filter { user ->
                        (user.username ?: "").lowercase().contains(term) ||
                            (user.email ?: "").lowercase().contains(term)
                    }
                }

                when {
                    loading && users.isEmpty() -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = BluePrimary)
                            }
                        }
                    }

                    filtered.isEmpty() -> {
                        item {
                            GlassSurface(modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 40.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (users.isEmpty()) {
                                            "No users yet."
                                        } else {
                                            "No matching users."
                                        },
                                        color = TextMuted
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        items(filtered, key = { it.id }) { user ->
                            UserRow(
                                user = user,
                                deleting = deletingId == user.id,
                                onDelete = { userToDelete = user }
                            )
                        }
                    }
                }
            }
        }
    }

    userToDelete?.let { user ->
        AlertDialog(
            onDismissRequest = { userToDelete = null },
            title = { Text("Delete user") },
            text = {
                Text(
                    "Delete \"${user.username ?: user.id}\"? This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteUser(user)
                        userToDelete = null
                    }
                ) {
                    Text("Delete", color = Error)
                }
            },
            dismissButton = {
                TextButton(onClick = { userToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AuthField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        visualTransformation = visualTransformation,
        trailingIcon = trailingIcon,
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = BluePrimary,
            unfocusedBorderColor = CardBorder,
            cursorColor = BlueTertiary,
            focusedLabelColor = BluePrimary,
            focusedContainerColor = Surface.copy(alpha = 0.6f),
            unfocusedContainerColor = Surface.copy(alpha = 0.6f)
        )
    )
}

@Composable
private fun UserRow(
    user: AdminUser,
    deleting: Boolean,
    onDelete: () -> Unit
) {
    val isAdmin = user.role.equals("ADMIN", ignoreCase = true)
    val enabled = user.enabled != false

    GlassSurface(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(BluePrimary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (user.username ?: "?").take(1).uppercase(),
                    color = BlueSecondary,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.username ?: "Unknown user",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = user.email ?: "No email",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 5.dp)
                ) {
                    LabelPill(
                        text = if (isAdmin) "Admin" else "User",
                        color = if (isAdmin) BlueSecondary else TextSecondary
                    )
                    LabelPill(
                        text = if (enabled) "Enabled" else "Disabled",
                        color = if (enabled) Success else Error
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            if (deleting) {
                CircularProgressIndicator(
                    color = Error,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "Delete user",
                        tint = Error
                    )
                }
            }
        }
    }
}

@Composable
private fun LabelPill(text: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color
        )
    }
}
