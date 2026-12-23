package it.polimi.webeep.feature.auth.presentation.components

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.components.LoadingIndicator
import it.polimi.webeep.core.ui.theme.WeBeepMotion
import it.polimi.webeep.core.ui.theme.WeBeepSpacing
import it.polimi.webeep.core.ui.util.bouncyClickable

private val LoginButtonMinHeight = 56.dp
private val ButtonShadowElevation = 10.dp
private val ButtonSpinnerSize = 26.dp

/** The call to action of the login, which swaps its label for a spinner while [isLoading]. It grows with the font size. */
@Composable
fun SsoLoginButton(isLoading: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val buttonShape = MaterialTheme.shapes.medium
    val loadingDescription = stringResource(R.string.login_loading)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LoginButtonMinHeight)
            .shadow(
                elevation = if (isLoading) 0.dp else ButtonShadowElevation,
                shape = buttonShape,
                clip = false,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            )
            .clip(buttonShape)
            .background(MaterialTheme.colorScheme.primary)
            .bouncyClickable(enabled = !isLoading, onClick = onClick)
            .semantics { if (isLoading) stateDescription = loadingDescription }
            .padding(horizontal = WeBeepSpacing.md, vertical = WeBeepSpacing.sm),
        contentAlignment = Alignment.Center
    ) {
        Crossfade(
            targetState = isLoading,
            animationSpec = WeBeepMotion.smooth(WeBeepMotion.SHORT_MS),
            label = "login_cta"
        ) { loading ->
            if (loading) {
                LoadingIndicator(size = ButtonSpinnerSize, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Login,
                        contentDescription = null,
                        modifier = Modifier.padding(end = WeBeepSpacing.xs),
                        tint = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = stringResource(R.string.login_sso_button),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        ),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
