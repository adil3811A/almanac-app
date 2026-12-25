package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.full_story
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource

private val CardShape = RoundedCornerShape(22.dp)

private val Open = expandVertically(almanacTween(), Alignment.Top) + fadeIn(almanacTween())
private val Close = shrinkVertically(almanacTween(), Alignment.Top) + fadeOut(almanacTween())

/**
 * @param glide true while the whole list is moving to a new topic. The list then animates the places
 * of the rows, so the row takes its new height at once and only fades. Two movements at the same
 * time would chase each other.
 */
@Composable
fun StoryRow(story: StoryItem, open: Boolean, glide: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val card = animateFloatAsState(if (open) 1f else 0f, almanacTween())
    val rank = animateColorAsState(if (open) AlmanacColors.Gold else AlmanacColors.Rank, almanacTween())
    val title = animateColorAsState(
        if (story.read && !open) AlmanacColors.Read else AlmanacColors.Text, almanacTween(),
    )
    Column(
        modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(CardShape)
            .drawBehind { drawRect(AlmanacColors.Card, alpha = card.value) },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    if (open) collapse { onToggle(); true } else expand { onToggle(); true }
                }
                .padding(start = 12.dp, top = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            BasicText(
                story.rank.toString(),
                Modifier.widthIn(min = 34.dp).padding(end = 8.dp),
                style = type.rank,
                color = { rank.value },
                softWrap = false,
            )
            Column {
                BasicText(story.title, style = type.headline, color = { title.value })
                BasicText(
                    story.meta,
                    Modifier.padding(top = 6.dp),
                    style = type.small,
                    color = { AlmanacColors.Small },
                )
            }
        }
        AnimatedVisibility(
            visible = open,
            enter = if (glide) fadeIn(almanacTween()) else Open,
            exit = if (glide) ExitTransition.None else Close,
        ) {
            Column(Modifier.fillMaxWidth().padding(start = 46.dp, end = 20.dp, bottom = 18.dp)) {
                BasicText(story.summary, style = type.summary, color = { AlmanacColors.Summary })
                // Opens the story in task 4. Hidden from TalkBack until it does something.
                BasicText(
                    stringResource(Res.string.full_story),
                    Modifier.padding(top = 12.dp).clearAndSetSemantics {},
                    style = type.topic,
                    color = { AlmanacColors.Gold },
                )
            }
        }
    }
}
