package com.example.scheduler.ui.dialogs

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.scheduler.R
import com.example.scheduler.data.model.AuthSession
import com.example.scheduler.ui.components.SoftButton
import com.example.scheduler.ui.theme.AccentBlue
import com.example.scheduler.ui.theme.BackgroundWhite
import com.example.scheduler.ui.theme.FillGray
import com.example.scheduler.ui.theme.InkPrimary
import com.example.scheduler.ui.theme.InkSecondary
import com.example.scheduler.ui.theme.LineGray
import com.example.scheduler.ui.theme.TodayRed
import com.example.scheduler.util.NotificationHelper

@Composable
fun SheetDialogShell(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = BackgroundWhite,
            shadowElevation = 16.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(color = InkPrimary),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_dialog),
                            tint = InkSecondary
                        )
                    }
                }
                content()
            }
        }
    }
}

@Composable
fun AuthDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    onSignIn: (email: String, password: String, onResult: (String?) -> Unit) -> Unit,
    onSignUp: (name: String, email: String, password: String, onResult: (String?, Boolean) -> Unit) -> Unit
) {
    var isSignUp by remember { mutableStateOf(false) }
    var displayName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf(initialEmail) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf("") }
    var infoMode by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = BackgroundWhite,
        unfocusedContainerColor = FillGray,
        focusedBorderColor = AccentBlue,
        unfocusedBorderColor = LineGray
    )

    SheetDialogShell(
        title = if (isSignUp) "Create account" else "Sign in",
        onDismiss = onDismiss
    ) {
        Text(
            text = if (isSignUp) {
                "Create an account using a TKMCE-style ID (it does not need to be a real inbox). The starting digits assign your class calendar; no email code is needed."
            } else {
                "Use your TKMCE email and password. Students can view their assigned class calendar and post notices; only class admins can edit events."
            },
            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
        )

        if (isSignUp) {
            OutlinedTextField(
                value = displayName,
                onValueChange = { if (it.length <= 80) displayName = it },
                label = { Text("Display name") },
                placeholder = { Text("Your name") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth().testTag("auth_name_input")
            )
        }

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("TKMCE ID") },
            placeholder = { Text("23xxxx@tkmce.ac.in") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth().testTag("auth_email_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Password") },
                singleLine = true,
                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier.weight(1f).testTag("auth_password_input")
            )
            SoftButton(
                text = if (showPassword) "Hide" else "Show",
                onClick = { showPassword = !showPassword }
            )
        }

        if (errorMsg.isNotBlank()) {
            Text(
                text = errorMsg,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (infoMode) AccentBlue else TodayRed
                )
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.End
        ) {
            SoftButton(
                text = when {
                    submitting -> if (isSignUp) "Creating…" else "Signing in…"
                    isSignUp -> "Create account"
                    else -> "Sign in"
                },
                primary = true,
                enabled = !submitting,
                onClick = {
                    errorMsg = ""
                    infoMode = false
                    submitting = true
                    if (isSignUp) {
                        onSignUp(displayName, email, password) { msg, isInfo ->
                            submitting = false
                            if (msg != null) {
                                errorMsg = msg
                                infoMode = isInfo
                            }
                        }
                    } else {
                        onSignIn(email, password) { msg ->
                            submitting = false
                            if (msg != null) errorMsg = msg
                        }
                    }
                },
                modifier = Modifier.testTag("auth_submit_button")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            Text(
                text = if (isSignUp) "Already have an account?" else "New to Schedul-ER?",
                style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary),
                textAlign = TextAlign.Center
            )
            SoftButton(
                text = if (isSignUp) "Sign in" else "Create account",
                onClick = {
                    isSignUp = !isSignUp
                    errorMsg = ""
                    infoMode = false
                },
                modifier = Modifier.testTag("auth_switch_mode_button")
            )
        }
    }
}

@Composable
fun ProfileDialog(
    session: AuthSession,
    notificationsEnabled: Boolean,
    onDismiss: () -> Unit,
    onSaveName: (String, (String) -> Unit) -> Unit,
    onSavePassword: (String, String, (String) -> Unit) -> Unit,
    onToggleNotifications: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var name by remember(session.displayName) { mutableStateOf(session.displayName) }
    var newPass by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf("") }
    var notifyNote by remember(notificationsEnabled) {
        mutableStateOf(
            if (notificationsEnabled) "Event reminders are enabled on this device."
            else "Notifications are not enabled on this device."
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleNotifications(true)
            notifyNote = "Event reminders are enabled on this device."
        } else {
            onToggleNotifications(false)
            notifyNote = "Notification permission denied. Enable it in system app settings."
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = BackgroundWhite,
        unfocusedContainerColor = FillGray,
        focusedBorderColor = AccentBlue,
        unfocusedBorderColor = LineGray
    )

    SheetDialogShell(title = "Profile", onDismiss = onDismiss) {
        Text(
            text = session.email,
            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
        )

        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 80) name = it },
            label = { Text("Display name") },
            placeholder = { Text("Your name") },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SoftButton(
                text = "Save name",
                primary = true,
                onClick = { onSaveName(name) { statusMsg = it } }
            )
        }

        if (statusMsg.isNotBlank()) {
            Text(
                text = statusMsg,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (statusMsg.contains("Could not") || statusMsg.contains("must") || statusMsg.contains("match")) TodayRed else AccentBlue
                )
            )
        }

        HorizontalDivider(color = LineGray, modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Change password",
            style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary, fontWeight = FontWeight.Bold)
        )
        OutlinedTextField(
            value = newPass,
            onValueChange = { newPass = it },
            placeholder = { Text("New password (at least 8 characters)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = confirmPass,
            onValueChange = { confirmPass = it },
            placeholder = { Text("Confirm new password") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier.fillMaxWidth()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SoftButton(
                text = "Update password",
                onClick = {
                    onSavePassword(newPass, confirmPass) { msg ->
                        statusMsg = msg
                        if (msg.contains("successfully")) {
                            newPass = ""
                            confirmPass = ""
                        }
                    }
                }
            )
        }

        HorizontalDivider(color = LineGray, modifier = Modifier.padding(vertical = 4.dp))

        Text(
            text = "Notifications on this device",
            style = MaterialTheme.typography.titleSmall.copy(color = InkPrimary, fontWeight = FontWeight.Bold)
        )
        Text(
            text = notifyNote,
            style = MaterialTheme.typography.bodyMedium.copy(color = InkSecondary)
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SoftButton(
                text = if (notificationsEnabled) "Disable notifications" else "Enable notifications",
                primary = true,
                onClick = {
                    if (notificationsEnabled) {
                        onToggleNotifications(false)
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !NotificationHelper.hasPermission(context)) {
                        permLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onToggleNotifications(true)
                    }
                }
            )
        }

        HorizontalDivider(color = LineGray, modifier = Modifier.padding(vertical = 6.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            SoftButton(
                text = "Sign out",
                danger = true,
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button")
            )
        }
    }
}
