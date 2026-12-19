package app.sprout.habits.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import app.sprout.habits.ui.theme.AsusualType
import app.sprout.habits.ui.theme.IconLabelGap
import app.sprout.habits.ui.theme.IconSizeChip
import app.sprout.habits.ui.theme.Space12
import app.sprout.habits.ui.theme.Space8
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.sprout.habits.R

/**
 * A question that needs an answer before going ahead (Delete this habit? Replace your data?), as a
 * sheet: the title, an optional [text], then Cancel | [action]. The app has no dialogs.
 * [actionRole] is [ButtonRole.Destructive] when the action can't be undone.
 */
@Composable
fun PromptSheet(
    title: String,
    action: String,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
    text: String? = null,
    actionRole: ButtonRole = ButtonRole.Primary,
    /** What the left button does, when it isn't Cancel. */
    secondary: String = stringResource(R.string.action_cancel),
    onSecondary: () -> Unit = onDismiss,
    /** Something went partly wrong, said in the error colour under the text. */
    warning: String? = null,
) {
    AsusualSheet(onDismissRequest = onDismiss) {
        SheetHeader(title, text)
        if (warning != null) {
            val colors = MaterialTheme.colorScheme
            Row(
                Modifier.padding(horizontal = SheetTitleInset).padding(bottom = Space12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(IconLabelGap),
            ) {
                Icon(painterResource(R.drawable.ic_warning), contentDescription = null, tint = colors.error, modifier = Modifier.size(IconSizeChip))
                Text(warning, style = AsusualType.supporting, color = colors.error)
            }
        }
        ButtonPair(
            secondaryLabel = secondary,
            onSecondary = onSecondary,
            primaryLabel = action,
            onPrimary = onAction,
            primaryRole = actionRole,
            modifier = Modifier.padding(horizontal = SheetSidePadding).padding(top = Space8).sheetBottomPadding(),
        )
    }
}
