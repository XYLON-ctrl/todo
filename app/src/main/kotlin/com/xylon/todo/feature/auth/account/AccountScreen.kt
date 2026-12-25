package com.xylon.todo.feature.auth.account

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xylon.todo.BuildConfig
import com.xylon.todo.R
import com.xylon.todo.core.ui.R as UiR
import com.xylon.todo.core.ui.component.TodoButton
import com.xylon.todo.core.ui.component.TodoButtonVariant
import com.xylon.todo.core.ui.component.TodoCard
import com.xylon.todo.core.ui.component.TodoScaffold
import com.xylon.todo.core.ui.component.TodoTopAppBar
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme
import com.xylon.todo.feature.auth.AuthTestTags

/**
 * The signed-in landing surface for this slice: identity, sign-out, and an honest note that the
 * task screens are not built yet. The debug catalog entry is compiled in only for debuggable
 * builds, so release users can never reach it.
 */
@Composable
fun AccountScreen(
    uiState: AccountUiState,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenCatalog: (() -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
) {
    TodoScaffold(
        modifier = modifier,
        topBar = { TodoTopAppBar(title = stringResource(R.string.auth_account_title)) },
        snackbarHost = snackbarHost,
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(horizontal = TodoTheme.spacing.screenGutter)
                .padding(top = TodoTheme.spacing.lg),
            verticalArrangement = Arrangement.spacedBy(TodoTheme.spacing.lg),
        ) {
            TodoCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(TodoTheme.spacing.lg),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = uiState.initials(),
                                style = TodoTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.auth_account_signed_in_as),
                            style = TodoTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = uiState.primaryName(),
                            style = TodoTheme.typography.titleMedium,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (uiState.primaryName() != uiState.user?.email.orEmpty()) {
                            Text(
                                text = uiState.user?.email.orEmpty(),
                                style = TodoTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.auth_account_tasks_soon),
                style = TodoTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            TodoButton(
                text = stringResource(UiR.string.todo_sign_out),
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(AuthTestTags.ACCOUNT_SIGN_OUT),
                icon = TodoIcons.SignOut,
                variant = TodoButtonVariant.Outlined,
                enabled = !uiState.signingOut,
                loading = uiState.signingOut,
            )

            Spacer(Modifier.height(TodoTheme.spacing.sectionGap))

            VersionFooter(onOpenCatalog = onOpenCatalog)
        }
    }
}

/**
 * Build identity. In debug builds a long press opens the design-system catalog, which keeps the
 * catalog off every release path while remaining reachable for design review.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun VersionFooter(onOpenCatalog: (() -> Unit)? = null) {
    val version = BuildConfig.VERSION_NAME
    val debugEntryEnabled = BuildConfig.DEBUG && onOpenCatalog != null
    Text(
        text = stringResource(R.string.auth_account_app_version, version),
        style = TodoTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (debugEntryEnabled) {
                    Modifier
                        .testTag(AuthTestTags.CATALOG_ENTRY)
                        .combinedClickable(onClick = {}, onLongClick = { onOpenCatalog?.invoke() })
                } else {
                    Modifier
                },
            ),
        textAlign = TextAlign.Center,
    )
}

/**
 * Name precedence: the `profiles` row, then the name carried in the session metadata (it is
 * written at signup but is client-editable), then the email. The profile wins because it is the
 * value the server stores and validates.
 */
internal fun AccountUiState.primaryName(): String =
    profileDisplayName?.takeIf { it.isNotBlank() }
        ?: user?.displayName?.takeIf { it.isNotBlank() }
        ?: user?.email.orEmpty()

/** First letter of [primaryName], so the avatar is never blank. */
internal fun AccountUiState.initials(): String {
    val source = primaryName().trim().takeIf { it.isNotEmpty() } ?: user?.email?.trim().orEmpty()
    return source.take(1).uppercase()
}
