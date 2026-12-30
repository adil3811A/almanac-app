package com.adil.almanac.ui

import almanac.shared.generated.resources.Res
import almanac.shared.generated.resources.clear_search
import almanac.shared.generated.resources.picker_none
import almanac.shared.generated.resources.picker_search
import almanac.shared.generated.resources.picker_title
import almanac.shared.generated.resources.see_all
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.adil.almanac.data.InterestGroup
import com.adil.almanac.data.InterestGroups
import com.adil.almanac.data.matches
import org.jetbrains.compose.resources.stringResource

/** Companies shown before "See all". */
private const val FEW = 6

/** Choosing interests. Not in the app while there is no For you tab (31 December 2026). Kept for later. The caller leaves room above it for its own back button. */
@Composable
fun Picker(picked: Set<String>, onToggle: (String) -> Unit, done: String, onDone: () -> Unit, modifier: Modifier = Modifier) {
    var query by rememberSaveable { mutableStateOf("") }
    var all by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val list = rememberLazyListState()
    // The iPhone keyboard has no close button, so a tap outside the field or a drag of the list closes it.
    val tapCloses = Modifier.pointerInput(focus) { detectTapGestures { focus.clearFocus() } }
    LaunchedEffect(list, focus) {
        list.interactionSource.interactions.collect { if (it is DragInteraction.Start) focus.clearFocus() }
    }
    val groups = remember(query) {
        InterestGroups.mapNotNull { group ->
            val found = group.interests.filter { it.matches(query) }
            if (found.isEmpty()) null else InterestGroup(group.name, found)
        }
    }

    Column(modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
        BasicText(
            stringResource(Res.string.picker_title),
            tapCloses.fillMaxWidth().padding(horizontal = 24.dp).semantics { heading() },
            style = type.title,
        )
        SearchField(
            query,
            onChange = { query = it },
            Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 16.dp),
        )
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().then(tapCloses),
            state = list,
            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp),
        ) {
            items(groups, key = { it.name }, contentType = { "group" }) { group ->
                val short = !all && query.isBlank() && group.interests.size > FEW
                val shown = if (short) group.interests.filterIndexed { i, it -> i < FEW || it.name in picked } else group.interests
                Column(
                    Modifier
                        .animateItem(almanacTween(200), almanacTween(), almanacTween(140))
                        .padding(bottom = 24.dp),
                ) {
                    BasicText(
                        group.name,
                        Modifier.padding(bottom = 10.dp).semantics { heading() },
                        style = type.note,
                        color = { AlmanacColors.Small },
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        shown.forEach { interest ->
                            Chip(interest.name, interest.name in picked) { onToggle(interest.name) }
                        }
                        if (shown.size < group.interests.size) {
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) { all = true }
                                    .heightIn(min = 48.dp)
                                    .padding(start = 4.dp, end = 12.dp),
                                Alignment.Center,
                            ) {
                                BasicText(
                                    stringResource(Res.string.see_all),
                                    style = type.choice,
                                    color = { AlmanacColors.Gold },
                                )
                            }
                        }
                    }
                }
            }
            if (groups.isEmpty()) {
                item(key = "none", contentType = "none") {
                    BasicText(
                        stringResource(Res.string.picker_none),
                        Modifier.animateItem(almanacTween(200), null, null).padding(top = 8.dp),
                        style = type.text,
                        color = { AlmanacColors.Soft },
                    )
                }
            }
        }
        GoldButton(
            done,
            onClick = {
                focus.clearFocus()
                onDone()
            },
            Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
        )
    }
}

@Composable
private fun Chip(name: String, on: Boolean, onToggle: () -> Unit) {
    val fill = animateColorAsState(if (on) AlmanacColors.Gold else AlmanacColors.Field, almanacTween(220))
    val text = animateColorAsState(if (on) AlmanacColors.Background else AlmanacColors.Text, almanacTween(220))
    Box(
        Modifier
            .clip(CircleShape)
            .drawBehind { drawRect(fill.value) }
            .toggleable(on, role = Role.Checkbox) { onToggle() }
            .heightIn(min = 48.dp)
            .padding(horizontal = 18.dp),
        Alignment.Center,
    ) { BasicText(name, style = type.choice, color = { text.value }) }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, modifier: Modifier) {
    val label = stringResource(Res.string.picker_search)
    val focus = LocalFocusManager.current
    BasicTextField(
        query,
        onChange,
        modifier.fillMaxWidth().semantics { contentDescription = label },
        singleLine = true,
        textStyle = type.text,
        cursorBrush = SolidColor(AlmanacColors.Gold),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
    ) { field ->
        Row(
            Modifier
                .heightIn(min = 52.dp)
                .clip(CircleShape)
                .background(AlmanacColors.Field)
                .padding(start = 18.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlyphIcon(Glyph.Search, 20.dp, AlmanacColors.Soft)
            Box(Modifier.weight(1f).padding(start = 10.dp)) {
                if (query.isEmpty()) BasicText(label, style = type.text, color = { AlmanacColors.Soft }, maxLines = 1)
                field()
            }
            if (query.isNotEmpty()) {
                GlyphButton(Glyph.Clear, stringResource(Res.string.clear_search), { onChange("") }, size = 18.dp)
            }
        }
    }
}
