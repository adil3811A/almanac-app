package com.adil.almanac

import com.adil.almanac.model.Model
import com.adil.almanac.model.ModelKind
import com.adil.almanac.model.ModelState
import com.adil.almanac.model.Summaries
import com.adil.almanac.model.Summary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Only plays the screens, for looking at them in a test build. Nothing is downloaded, no article is read,
 * and it forgets everything when the app closes. Replace it with the real [Summaries].
 */
class PretendSummaries : Summaries {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var work: Job? = null
    private val stories = mutableMapOf<Long, MutableStateFlow<Summary>>()

    override val models = listOf(
        Model("small", ModelKind.Small, 487_000_000, best = true),
        Model("better", ModelKind.Better, 2_482_000_000),
    )
    override val state = MutableStateFlow(ModelState())
    override val arrived = MutableStateFlow(0L)

    override fun download(model: Model) = bring(model)

    override fun import() = bring(Model("own", ModelKind.Imported, 1_200_000_000))

    private fun bring(model: Model) {
        work?.cancel()
        arrived.value = 0
        state.update { it.copy(coming = model, checking = false) }
        work = scope.launch {
            // In steps, as a real download reports them.
            for (step in 1..40) {
                delay(250)
                arrived.value = model.bytes * step / 40
            }
            delay(600)
            state.update { it.copy(checking = true) }
            delay(3000)
            state.value = ModelState(installed = model)
        }
    }

    override fun cancel() {
        work?.cancel()
        state.update { ModelState(installed = it.installed) }
        arrived.value = 0
    }

    override fun remove() {
        state.value = ModelState()
    }

    override fun of(story: Long) = stories.getOrPut(story) { MutableStateFlow(Summary.None) }

    override fun summarise(story: Long) {
        val summary = of(story)
        if (summary.value != Summary.None) return
        summary.value = Summary.Reading
        scope.launch {
            delay(2200)
            // Every fourth story shows what a site that blocks apps looks like.
            if (story % 4 == 0L) {
                summary.value = Summary.Blocked
                return@launch
            }
            var text = ""
            for (word in SAMPLE.split(' ')) {
                text = if (text.isEmpty()) word else "$text $word"
                summary.value = Summary.Written(text)
                delay(70)
            }
        }
    }

    override fun report(story: Long) = Unit
}

private const val SAMPLE = "This is only a sample, to show how a summary looks. " +
    "The real one will have two short sentences about this article, once a model is connected."
