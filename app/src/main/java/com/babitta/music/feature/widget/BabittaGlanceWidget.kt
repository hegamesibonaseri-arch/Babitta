package com.babitta.music.feature.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.babitta.music.MainActivity

object BabittaWidgetKeys {
    val TRACK_TITLE = stringPreferencesKey("widget_track_title")
    val TRACK_ARTIST = stringPreferencesKey("widget_track_artist")
    val SOURCE_LABEL = stringPreferencesKey("widget_source_label")
    val IS_PLAYING = booleanPreferencesKey("widget_is_playing")
}

class BabittaGlanceWidget : GlanceAppWidget() {

    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val prefs = currentState<Preferences>()
            BabittaWidgetContent(
                title = prefs[BabittaWidgetKeys.TRACK_TITLE] ?: "Babitta",
                artist = prefs[BabittaWidgetKeys.TRACK_ARTIST] ?: "Tap to open library",
                sourceLabel = prefs[BabittaWidgetKeys.SOURCE_LABEL] ?: "Offline • Local Folder",
                isPlaying = prefs[BabittaWidgetKeys.IS_PLAYING] ?: false
            )
        }
    }
}

@Composable
private fun BabittaWidgetContent(
    title: String,
    artist: String,
    sourceLabel: String,
    isPlaying: Boolean
) {
    val obsidian = ColorProvider(Color(0xFF101114))
    val charcoal = ColorProvider(Color(0xFF1A1B1F))
    val gold = ColorProvider(Color(0xFFD4AF37))
    val textPrimary = ColorProvider(Color(0xFFF5F5F7))
    val textSecondary = ColorProvider(Color(0xFF9EA0A8))

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(obsidian)
            .cornerRadius(20.dp)
            .padding(14.dp)
            .clickable(actionRunCallback<OpenBabittaAction>()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = sourceLabel,
                    style = TextStyle(color = gold, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                )
                Spacer(GlanceModifier.height(2.dp))
                Text(
                    text = title,
                    maxLines = 1,
                    style = TextStyle(color = textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = artist,
                    maxLines = 1,
                    style = TextStyle(color = textSecondary, fontSize = 13.sp)
                )
            }

            Spacer(GlanceModifier.width(12.dp))

            Row(
                modifier = GlanceModifier
                    .background(charcoal)
                    .cornerRadius(14.dp)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⏮",
                    style = TextStyle(color = textPrimary, fontSize = 18.sp),
                    modifier = GlanceModifier
                        .padding(horizontal = 6.dp)
                        .clickable(actionRunCallback<PrevTrackAction>())
                )
                Text(
                    text = if (isPlaying) "⏸" else "▶",
                    style = TextStyle(color = gold, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    modifier = GlanceModifier
                        .padding(horizontal = 8.dp)
                        .clickable(actionRunCallback<PlayPauseAction>())
                )
                Text(
                    text = "⏭",
                    style = TextStyle(color = textPrimary, fontSize = 18.sp),
                    modifier = GlanceModifier
                        .padding(horizontal = 6.dp)
                        .clickable(actionRunCallback<NextTrackAction>())
                )
            }
        }
    }
}

class BabittaWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BabittaGlanceWidget()
}

class OpenBabittaAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        context.startActivity(intent)
    }
}

class PlayPauseAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.sendBroadcast(Intent("com.babitta.music.ACTION_PLAY_PAUSE").setPackage(context.packageName))
    }
}

class NextTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.sendBroadcast(Intent("com.babitta.music.ACTION_NEXT").setPackage(context.packageName))
    }
}

class PrevTrackAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.sendBroadcast(Intent("com.babitta.music.ACTION_PREV").setPackage(context.packageName))
    }
}
