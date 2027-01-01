package com.scamchickenwings.todoapp.ui.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.scamchickenwings.todoapp.MainActivity
import com.scamchickenwings.todoapp.R
import com.scamchickenwings.todoapp.core.language.inAppLanguage
import com.scamchickenwings.todoapp.core.language.inLanguage
import com.scamchickenwings.todoapp.core.time.shortDate
import com.scamchickenwings.todoapp.domain.model.ThemeMode
import com.scamchickenwings.todoapp.reminder.ReminderLink
import com.scamchickenwings.todoapp.ui.components.HabitIcon
import com.scamchickenwings.todoapp.ui.dashboard.TileState
import com.scamchickenwings.todoapp.ui.dashboard.TodayHabit
import com.scamchickenwings.todoapp.ui.dashboard.progressOf
import com.scamchickenwings.todoapp.ui.theme.Spacing
import com.scamchickenwings.todoapp.ui.theme.StickerColor
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.time.LocalDate
import kotlinx.coroutines.flow.first

/** Glance builds the widget and its actions itself, so they ask Hilt for what they need. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun source(): WidgetSource
}

private fun sourceOf(context: Context): WidgetSource =
    EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java).source()

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()
}

/**
 * W01 (F14): today's habits with a sticker to tap on each. The design has no frame for it, so it follows
 * the habit card. RemoteViews can't load the app's fonts, tilt a sticker or animate, so it does none of these.
 */
class TodayWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = sourceOf(context).observe()
        val first = states.first() // read before drawing, so the widget never shows an empty frame
        provideContent {
            val state by remember { states }.collectAsState(first)
            val context = LocalContext.current
            // The launcher's context is in the phone's language, not the app's.
            val texts = remember(context, state) {
                (state as? WidgetState.Loaded)?.let { context.inLanguage(it.language) } ?: context.inAppLanguage()
            }
            CompositionLocalProvider(LocalContext provides texts) { WidgetContent(state) }
        }
    }
}

private val HabitIdKey = ActionParameters.Key<Long>("habit_id")
private val DateKey = ActionParameters.Key<Long>("date")
private val DoneKey = ActionParameters.Key<Boolean>("done")

/** Public, because Glance creates it by name. */
class ToggleHabitAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[HabitIdKey] ?: return
        val date = parameters[DateKey] ?: return
        sourceOf(context).toggle(habitId, LocalDate.ofEpochDay(date), done = parameters[DoneKey] == true)
        TodayWidget().update(context, glanceId)
    }
}

@Composable
internal fun WidgetContent(state: WidgetState) {
    val context = LocalContext.current
    val colors = WidgetColors((state as? WidgetState.Loaded)?.theme ?: ThemeMode.SYSTEM)
    Column(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(colors.surface)
            .cornerRadius(20.dp) // shapes.page; Android 12 and later
            .padding(horizontal = Spacing.x12, vertical = Spacing.x8),
    ) {
        when (state) {
            WidgetState.Failed -> Message(context.getString(R.string.widget_failed), colors)
            is WidgetState.Loaded -> {
                Header(state, colors)
                if (state.habits.isEmpty()) {
                    Message(context.getString(R.string.widget_empty), colors)
                } else {
                    LazyColumn(GlanceModifier.fillMaxSize()) {
                        items(state.habits, itemId = { it.habit.id }) { HabitRow(it, state.date, colors) }
                    }
                }
            }
        }
    }
}

/** "Mon, 28 Dec" and "2 of 5 done". */
@Composable
private fun Header(state: WidgetState.Loaded, colors: WidgetColors) {
    val context = LocalContext.current
    val locale = context.resources.configuration.locales[0]
    val date = shortDate(state.date, locale)
    val progress = progressOf(state.habits)
    Row(
        GlanceModifier.fillMaxWidth().padding(vertical = Spacing.x8).clickable(actionStartActivity(openApp(context))),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            date,
            modifier = GlanceModifier.defaultWeight(),
            style = TextStyle(colors.onSurface, 16.sp, FontWeight.Bold),
            maxLines = 1,
        )
        if (progress.done + progress.left > 0) {
            Text(
                context.getString(R.string.widget_progress, progress.done, progress.done + progress.left),
                style = TextStyle(colors.onSurfaceVariant, 14.sp, FontWeight.Medium),
                maxLines = 1,
            )
        }
    }
}

/** Tapping the name opens the habit; tapping the sticker checks in. */
@Composable
private fun HabitRow(item: TodayHabit, date: LocalDate, colors: WidgetColors) {
    val context = LocalContext.current
    val habit = item.habit
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            GlanceModifier
                .defaultWeight()
                .padding(vertical = Spacing.x4)
                .clickable(actionStartActivity(ReminderLink.Habit(habit.id).putInto(openApp(context)))),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                GlanceModifier.size(36.dp).background(StickerColor.fromHex(habit.color).color).cornerRadius(10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Symbol(HabitIcon.fromKey(habit.icon).drawable, colors.stickerOn, 22)
            }
            Spacer(GlanceModifier.width(Spacing.x12))
            Text(
                habit.name,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(colors.onSurface, 16.sp, FontWeight.Medium),
                maxLines = 2,
            )
        }
        Sticker(item, date, colors)
    }
}

/** The 48 dp touch target around the sticker: an empty slot, "3/8", a tick on the habit's colour, or skipped. */
@Composable
private fun Sticker(item: TodayHabit, date: LocalDate, colors: WidgetColors) {
    val context = LocalContext.current
    val habit = item.habit
    val label = when (item.state) {
        TileState.Due -> context.getString(R.string.stamp_due, habit.name)
        TileState.Partial -> context.getString(R.string.stamp_partial, habit.name, item.count, habit.targetCount)
        TileState.Done -> context.getString(R.string.stamp_done, habit.name)
        TileState.Skipped -> context.getString(R.string.stamp_skipped, habit.name)
    }
    val target = GlanceModifier.size(48.dp).semantics { contentDescription = label }
    Box(
        // A skipped day is changed in the app, as on the Today screen.
        if (item.state == TileState.Skipped) target else target.clickable(
            actionRunCallback<ToggleHabitAction>(
                actionParametersOf(
                    HabitIdKey to habit.id,
                    DateKey to date.toEpochDay(),
                    DoneKey to (item.state == TileState.Done),
                ),
            ),
        ),
        contentAlignment = Alignment.Center,
    ) {
        val shape = GlanceModifier.size(36.dp).cornerRadius(10.dp)
        when (item.state) {
            TileState.Due -> Symbol(R.drawable.widget_sticker_slot, colors.stickerSlot, 36)
            TileState.Partial -> {
                Symbol(R.drawable.widget_sticker_slot, colors.schedule, 36)
                Text(
                    context.getString(R.string.stamp_count, item.count, habit.targetCount),
                    style = TextStyle(colors.schedule, 12.sp, FontWeight.Bold),
                    maxLines = 1,
                )
            }
            TileState.Done -> Box(
                shape.background(StickerColor.fromHex(habit.color).color),
                contentAlignment = Alignment.Center,
            ) { Symbol(R.drawable.ic_check, colors.stickerOn, 24) }
            TileState.Skipped -> Box(shape.background(colors.sunken), contentAlignment = Alignment.Center) {
                Symbol(R.drawable.ic_skip_forward, colors.onSurfaceVariant, 20)
            }
        }
    }
}

@Composable
private fun Symbol(drawable: Int, tint: androidx.glance.unit.ColorProvider, size: Int) = Image(
    ImageProvider(drawable),
    contentDescription = null, // said by the row or the sticker's label
    modifier = GlanceModifier.size(size.dp),
    colorFilter = ColorFilter.tint(tint),
)

@Composable
private fun Message(text: String, colors: WidgetColors) = Box(
    GlanceModifier.fillMaxSize().clickable(actionStartActivity(openApp(LocalContext.current))),
    contentAlignment = Alignment.Center,
) {
    Text(text, style = TextStyle(colors.onSurfaceVariant, 14.sp))
}

/** The same flags as a tapped notification, so an open app comes forward instead of starting twice. */
private fun openApp(context: Context): Intent = Intent(context, MainActivity::class.java)
    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
