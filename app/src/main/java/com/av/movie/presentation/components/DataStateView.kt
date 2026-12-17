package com.av.movie.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.av.avmovie.R
import com.av.movie.core.network.DataErrorType
import com.av.movie.presentation.testing.TestTags
import com.av.movie.ui.theme.AVMovieTheme
import com.av.movie.ui.theme.LocalAVMovieColors
import com.av.movie.ui.theme.White

@Composable
fun DataStateView(
    @DrawableRes iconRes: Int,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    retryLabel: String = stringResource(R.string.common_retry),
    onRetry: (() -> Unit)? = null,
    retryButtonTestTag: String = TestTags.DATA_STATE_RETRY_BUTTON
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 24.dp)
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = null,
                tint = LocalAVMovieColors.current.textMuted,
                modifier = Modifier.size(56.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (onRetry != null) {
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = onRetry,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = White
                    ),
                    contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                    modifier = Modifier.testTag(retryButtonTestTag)
                ) {
                    Text(
                        text = retryLabel,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun DataErrorStateView(
    errorType: DataErrorType,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    errorCode: String? = null,
    retryButtonTestTag: String = TestTags.DATA_STATE_RETRY_BUTTON
) {
    val iconRes = when (errorType) {
        DataErrorType.NETWORK -> R.drawable.ic_state_no_network
        DataErrorType.API -> R.drawable.ic_state_api_error
    }
    val titleRes = when (errorType) {
        DataErrorType.NETWORK -> R.string.state_network_error_title
        DataErrorType.API -> R.string.state_api_error_title
    }
    val description = when (errorType) {
        DataErrorType.NETWORK -> stringResource(R.string.state_network_error_description)
        DataErrorType.API -> {
            val normalizedCode = errorCode?.trim()?.takeIf { it.isNotEmpty() }
            if (normalizedCode != null) {
                stringResource(R.string.state_api_error_description_with_code, normalizedCode)
            } else {
                stringResource(R.string.state_api_error_description)
            }
        }
    }

    DataStateView(
        iconRes = iconRes,
        title = stringResource(titleRes),
        description = description,
        onRetry = onRetry,
        retryButtonTestTag = retryButtonTestTag,
        modifier = modifier
    )
}

@Preview(showBackground = true)
@Composable
private fun DataStateViewNetworkErrorLightPreview() {
    AVMovieTheme(darkTheme = false) {
        DataErrorStateView(
            errorType = DataErrorType.NETWORK,
            onRetry = {},
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF181A20)
@Composable
private fun DataStateViewApiErrorDarkPreview() {
    AVMovieTheme(darkTheme = true) {
        DataErrorStateView(
            errorType = DataErrorType.API,
            onRetry = {},
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DataStateViewEmptyLightPreview() {
    AVMovieTheme(darkTheme = false) {
        DataStateView(
            iconRes = R.drawable.ic_state_empty,
            title = "No movies available",
            description = "There are no movies to display right now.",
            modifier = Modifier.fillMaxSize()
        )
    }
}