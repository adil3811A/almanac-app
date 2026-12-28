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
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource

private val CardShape = RoundedCornerShape(22.dp)

private val Open = expandVertically(almanacTween(), Alignment.Top) + fadeIn(almanacTween())
private val Close = shrinkVertically(almanacTween(), Alignment.Top) + fadeOut(almanacTween())

/**
 * @param glide true while the whole list is moving to a new topic. The list then animates the places
 * of the rows, so the row takes its new height at once and only fades. Two movements at the same
 * time would chase each other.
 * @param onCard where the card is, so the story can grow out of it.
 */
@Composable
fun StoryRow(
    story: StoryItem,
    open: Boolean,
    playing: Boolean,
    glide: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    onCard: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val card = animateFloatAsState(if (open) 1f else 0f, almanacTween())
    val rank = animateColorAsState(if (open || playing) AlmanacColors.Gold else AlmanacColors.Rank, almanacTween())
    val title = animateColorAsState(
        if (story.read && !open) AlmanacColors.Read else AlmanacColors.Text, almanacTween(),
    )
    Column(
        modifier
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .onPlaced(onCard)
            .clip(CardShape)
            .drawBehind { drawRect(AlmanacColors.Card, alpha = card.value) },
    ) {
        StoryHead(
            story,
            rank = { rank.value },
            title = { title.value },
            modifier = Modifier
                .clickable(role = Role.Button, onClick = onToggle)
                .semantics {
                    if (open) collapse { onToggle(); true } else expand { onToggle(); true }
                },
        ) {
            // A closed card is only its headline.
            AnimatedVisibility(
                visible = open,
                enter = if (glide) fadeIn(almanacTween()) else Open,
                exit = if (glide) ExitTransition.None else Close,
            ) { StoryMeta(story) }
        }
        AnimatedVisibility(
            visible = open,
            enter = if (glide) fadeIn(almanacTween()) else Open,
            exit = if (glide) ExitTransition.None else Close,
        ) {
            StorySummary(story, Modifier.clickable(role = Role.Button, onClick = onOpen))
        }
    }
}

/** Rank and headline, with [under] below it. Also drawn by the story while it grows out of the card. */
@Composable
fun StoryHead(
    story: StoryItem,
    rank: ColorProducer,
    title: ColorProducer,
    modifier: Modifier = Modifier,
    others: Modifier = Modifier,
    titleModifier: Modifier = Modifier,
    onTitleText: ((TextLayoutResult) -> Unit)? = null,
    under: @Composable () -> Unit,
) = Row(modifier.fillMaxWidth().padding(start = 12.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)) {
    BasicText(
        story.rank.toString(),
        others.widthIn(min = 34.dp).padding(end = 8.dp),
        style = type.rank,
        color = rank,
        softWrap = false,
    )
    Column {
        BasicText(story.title, titleModifier, style = type.headline, color = title, onTextLayout = onTitleText)
        under()
    }
}

/** Source and age. */
@Composable
fun StoryMeta(story: StoryItem, modifier: Modifier = Modifier) =
    BasicText(story.meta, modifier.padding(top = 6.dp), style = type.small, color = { AlmanacColors.Small })

@Composable
fun StorySummary(story: StoryItem, modifier: Modifier = Modifier) =
    Column(modifier.fillMaxWidth().padding(start = 46.dp, end = 20.dp, bottom = 18.dp)) {
        if (story.text.isNotBlank()) {
            BasicText(
                story.text, Modifier.padding(bottom = 12.dp), style = type.summary, color = { AlmanacColors.Summary },
            )
        }
        BasicText(
            stringResource(Res.string.full_story),
            style = type.topic,
            color = { AlmanacColors.Gold },
        )
    }
