package com.rdf112.sweep.presentation.widget

import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.text.format.Formatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.rdf112.sweep.MainActivity
import com.rdf112.sweep.R
import com.rdf112.sweep.work.ProactivePerformanceScheduler

class MidiastoreGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        ProactivePerformanceScheduler.onAppOrWidgetActive(context)
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        val freePercent = (freeBytes * 100 / stat.totalBytes.coerceAtLeast(1L)).toInt()
        val free = Formatter.formatFileSize(context, freeBytes)
        provideContent {
            WidgetContent(context, free, freePercent)
        }
    }

    @Composable
    private fun WidgetContent(context: Context, free: String, freePercent: Int) {
        val white = ColorProvider(Color(0xFFFFFFFF))
        Column(
            modifier = GlanceModifier.fillMaxSize()
                .background(ColorProvider(Color(0xFF111318)))
                .padding(14.dp),
            verticalAlignment = Alignment.Vertical.CenterVertically,
        ) {
            Text(
                text = context.getString(R.string.widget_free_space, freePercent, free),
                style = TextStyle(color = white, fontSize = 18.sp),
            )
            Row(modifier = GlanceModifier.padding(top = 10.dp)) {
                Text(
                    text = context.getString(R.string.widget_clean),
                    style = TextStyle(color = white, fontSize = 14.sp),
                    modifier = GlanceModifier.background(ColorProvider(Color(0xFF2563EB)))
                        .clickable(actionStartActivity(Intent(context, MainActivity::class.java).putExtra("open_tab", "clean")))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
                Text(
                    text = context.getString(R.string.widget_maria),
                    style = TextStyle(color = white, fontSize = 14.sp),
                    modifier = GlanceModifier.padding(start = 8.dp)
                        .background(ColorProvider(Color(0xFF1C1C1E)))
                        .clickable(actionStartActivity(Intent(context, MainActivity::class.java).putExtra("open_maria_ai", true)))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

class MidiastoreGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MidiastoreGlanceWidget()
}
