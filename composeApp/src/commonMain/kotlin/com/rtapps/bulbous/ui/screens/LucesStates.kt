package com.rtapps.bulbous.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rtapps.bulbous.ui.components.SquircleIconBox
import com.rtapps.bulbous.ui.theme.BulbousShapes
import com.rtapps.bulbous.ui.theme.Spacing
import org.jetbrains.compose.resources.stringResource
import bulbous.composeapp.generated.resources.Res
import bulbous.composeapp.generated.resources.add_first_bulb
import bulbous.composeapp.generated.resources.initializing
import bulbous.composeapp.generated.resources.no_bulbs_found
import bulbous.composeapp.generated.resources.no_bulbs_found_description
import bulbous.composeapp.generated.resources.scanning_network
import bulbous.composeapp.generated.resources.searching_nearby

/** First-run state: the repository has not finished loading the persisted home yet. */
@Composable
internal fun InitializingState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(48.dp), strokeWidth = 3.dp)
        Spacer(modifier = Modifier.height(Spacing.MD))
        Text(
            text = stringResource(Res.string.initializing),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** No bulbs in this home: the one obvious next step (add the first bulb) is the whole surface. */
@Composable
internal fun EmptyState(onSetupClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(Spacing.XL),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SquircleIconBox(
            size = 120.dp,
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ) {
            Icon(
                imageVector = Icons.Filled.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(Spacing.XL))
        Text(
            text = stringResource(Res.string.no_bulbs_found),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(Spacing.XS))
        Text(
            text = stringResource(Res.string.no_bulbs_found_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(Spacing.XXL))
        Button(
            onClick = { onSetupClick() },
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = BulbousShapes.pill
        ) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(modifier = Modifier.width(Spacing.XS))
            Text(stringResource(Res.string.add_first_bulb))
        }
    }
}

/** Nothing stored yet and a discovery is running: the list is coming, not missing. */
@Composable
internal fun DiscoveringState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                modifier = Modifier.size(100.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
            )
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(Spacing.XL))
        Text(
            text = stringResource(Res.string.scanning_network),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(Res.string.searching_nearby),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
