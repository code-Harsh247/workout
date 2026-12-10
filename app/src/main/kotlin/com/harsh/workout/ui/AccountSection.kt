package com.harsh.workout.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.harsh.workout.cloud.Account
import com.harsh.workout.cloud.AccountState

/** The "Account" block in Settings. */
@Composable
fun AccountGroup(account: Account, onSignOut: () -> Unit, onDelete: () -> Unit) {
    val screen = LocalContext.current
    val state = account.state
    Group("Account") {
        when (state) {
            is AccountState.SignedOut ->
                SettingRow("Sign in with Google", "", divider = false) { account.signIn(screen) }

            is AccountState.Working -> Box(Modifier.padding(16.dp)) {
                Label(state.message, 15, color = Palette.text3, line = 20)
            }

            is AccountState.SignedIn -> {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Label(state.email, 15, weight = Medium, line = 20, maxLines = 1)
                    val status = when {
                        state.problem != null -> "Not syncing"
                        state.waiting -> "Waiting to sync"
                        else -> "Synced"
                    }
                    Label(
                        status, 13, line = 18,
                        color = if (state.problem != null) Palette.danger else Palette.muted,
                    )
                }
                SettingRow("Sign out", "", onClick = onSignOut)
                SettingRow("Delete account", "", onClick = onDelete)
            }
        }
    }
    val note = when (state) {
        is AccountState.SignedOut -> state.message ?: "Back up your data and sync it across phones. By invitation."
        is AccountState.SignedIn -> state.problem
        is AccountState.Working -> null
    }
    if (note != null) Label(note, 13, Modifier.padding(top = 8.dp), color = Palette.muted, line = 18)
}

@Composable
fun SignOutSheet(unsent: Boolean, onCancel: () -> Unit, onSignOut: () -> Unit) {
    SheetTitle(
        if (unsent) "Some changes haven’t synced" else "Sign out?",
        if (unsent) "Signing out now loses them. Connect to the internet and let them sync first."
        else "Your data stays in your account and is removed from this phone.",
    )
    Row(Modifier.padding(top = 24.dp).height(56.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SecondaryButton(if (unsent) "Stay signed in" else "Cancel", Modifier.weight(1f), onClick = onCancel)
        PrimaryButton(
            if (unsent) "Sign out anyway" else "Sign out", Modifier.weight(1f),
            fill = if (unsent) Palette.danger else LocalAccent.current, onClick = onSignOut,
        )
    }
}
