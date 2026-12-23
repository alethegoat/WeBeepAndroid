package it.polimi.webeep.feature.auth.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.theme.WeBeepTheme
import it.polimi.webeep.feature.auth.presentation.LoginUiState

/** The login card never stretches past this, even on tablets. */
private val LoginCardMaxWidth = 480.dp

private val CardBorderWidth = 1.dp
private const val ENTRANCE_FROM_Y = 40f

/** Glass card with the SSO button, plus the "unofficial app" disclaimer under it. */
@Composable
fun LoginPanel(
    visible: Boolean,
    state: LoginUiState,
    onLoginClick: () -> Unit,
    onOpenInBrowserClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.widthIn(max = LoginCardMaxWidth),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LoginCard(
            state = state,
            onLoginClick = onLoginClick,
            onOpenInBrowserClick = onOpenInBrowserClick,
            modifier = Modifier.loginEntrance(visible = visible, fromY = ENTRANCE_FROM_Y)
        )

        Text(
            text = stringResource(R.string.login_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .loginEntrance(visible = visible)
                .padding(top = WeBeepSpacing.md)
        )
    }
}

@Composable
private fun LoginCard(state: LoginUiState, onLoginClick: () -> Unit, onOpenInBrowserClick: () -> Unit, modifier: Modifier = Modifier) {
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val cardShape = MaterialTheme.shapes.extraLarge
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                color = MaterialTheme.colorScheme.surface.copy(
                    alpha = if (isDark) 0.28f else 0.72f
                ),
                shape = cardShape
            )
            .border(
                width = CardBorderWidth,
                brush = Brush.linearGradient(
                    listOf(
                        WeBeepTheme.colors.glassHighlight.copy(alpha = if (isDark) 0.28f else 0.78f),
                        WeBeepTheme.colors.glassHighlight.copy(alpha = 0.06f)
                    )
                ),
                shape = cardShape
            )
            .padding(WeBeepSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.login_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = WeBeepSpacing.lg)
        )
        SsoLoginButton(isLoading = state is LoginUiState.Loading, onClick = onLoginClick)
        if (state is LoginUiState.Idle && state.offerBrowser) {
            TextButton(onClick = onOpenInBrowserClick, modifier = Modifier.padding(top = WeBeepSpacing.sm)) {
                Text(text = stringResource(R.string.login_open_in_browser), textAlign = TextAlign.Center)
            }
        }
    }
}
