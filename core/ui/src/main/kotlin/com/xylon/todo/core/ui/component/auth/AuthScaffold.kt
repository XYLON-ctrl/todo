package com.xylon.todo.core.ui.component.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.xylon.todo.core.ui.component.TodoButton
import com.xylon.todo.core.ui.component.TodoButtonVariant
import com.xylon.todo.core.ui.theme.TodoIcons
import com.xylon.todo.core.ui.theme.TodoTheme

/** Widest the form column gets; beyond this the content stays centred instead of stretching. */
private val MaxFormWidth = 420.dp

/**
 * Shared layout for every authentication screen: brand mark, a heading pair, and a form column
 * that stays readable on small phones and centred on tablets.
 *
 * The whole column scrolls and the bottom is padded for the keyboard, so a short screen with a
 * large font still reaches the submit button. Headings carry [heading] semantics so TalkBack
 * users can jump between them.
 */
@Composable
fun AuthScaffold(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    footer: @Composable (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val horizontalPadding = if (maxWidth < 360.dp) {
                TodoTheme.spacing.lg
            } else {
                TodoTheme.spacing.screenGutter
            }
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = MaxFormWidth)
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .padding(top = TodoTheme.spacing.giant, bottom = TodoTheme.spacing.sectionGap),
            ) {
                AuthBrandMark()
                Spacer(Modifier.height(TodoTheme.spacing.giant))
                Text(
                    text = title,
                    style = TodoTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(Modifier.height(TodoTheme.spacing.sm))
                Text(
                    text = subtitle,
                    style = TodoTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(TodoTheme.spacing.xxxl))
                content()
                if (footer != null) {
                    Spacer(Modifier.height(TodoTheme.spacing.xxl))
                    footer()
                }
            }
        }
    }
}

/** Product mark: a tinted rounded tile with the check glyph, followed by the wordmark. */
@Composable
fun AuthBrandMark(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TodoTheme.spacing.md),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Icon(
                imageVector = TodoIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .size(40.dp)
                    .padding(9.dp),
            )
        }
        Text(
            text = "Todo",
            style = TodoTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

/**
 * Prompt plus a single text action, used for "New here? Create an account" style footers.
 * The action keeps a 48dp touch target even though it reads as inline text.
 */
@Composable
fun AuthFooterLink(
    prompt: String,
    actionLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = prompt,
            style = TodoTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(TodoTheme.spacing.xs))
        TodoButton(
            text = actionLabel,
            onClick = onClick,
            variant = TodoButtonVariant.Text,
        )
    }
}
