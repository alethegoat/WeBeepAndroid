package it.polimi.webeep.feature.auth.presentation.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.polimi.webeep.R
import it.polimi.webeep.core.ui.theme.WeBeepSpacing

private val LogoSize = 96.dp
private val LogoShadowElevation = 18.dp
private const val ENTRANCE_FROM_Y = -36f

/** Logo, app name and university, coming in from above once [visible]. */
@Composable
fun BrandHeader(visible: Boolean, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.loginEntrance(visible = visible, fromY = ENTRANCE_FROM_Y),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.ic_webeep_mark),
            // Decorative: the name is written right below it.
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(LogoSize)
                .shadow(LogoShadowElevation, MaterialTheme.shapes.large, clip = false)
                .clip(MaterialTheme.shapes.large)
        )
        Spacer(modifier = Modifier.height(WeBeepSpacing.lg))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.displaySmall.copy(
                color = MaterialTheme.colorScheme.onBackground
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = stringResource(R.string.politecnico_milano),
            style = MaterialTheme.typography.titleSmall.copy(
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = WeBeepSpacing.xxs)
        )
    }
}
