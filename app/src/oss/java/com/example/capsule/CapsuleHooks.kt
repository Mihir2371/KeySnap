package com.example.capsule

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import android.provider.Settings
import android.content.Intent
import android.net.Uri
import android.view.WindowManager.LayoutParams
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.data.RunRecord
import com.example.data.WhatsNewRelease
import com.example.service.bridge.BridgeTrigger
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Lightweight in-process Key Capsule. It never participates in shortcut execution. */
object CapsuleHooks {
    const val AVAILABLE=true
    private const val PREFS="keysnap_capsule"
    private const val ENABLED="enabled"
    private const val COLOR="color"
    private val enabled=MutableStateFlow(true)
    private val main=Handler(Looper.getMainLooper())
    private var view:TextView?=null
    private var window:WindowManager?=null
    private var runId:Long?=null
    private var contextRef:Context?=null
    private val colors=listOf(0xFF252525.toInt(),0xFF1565C0.toInt(),0xFF008577.toInt(),0xFF7B1FA2.toInt(),0xFFB45309.toInt(),0xFFB3261E.toInt())
    fun prepare(context:Context) {
        val c=context.applicationContext;contextRef=c
        enabled.value=c.getSharedPreferences(PREFS,0).getBoolean(ENABLED,true)
    }
    fun setEnabled(context:Context,value:Boolean){context.getSharedPreferences(PREFS,0).edit().putBoolean(ENABLED,value).apply();enabled.value=value}
    fun color(context:Context)=context.getSharedPreferences(PREFS,0).getInt(COLOR,colors[0])
    fun setColor(context:Context,value:Int){context.getSharedPreferences(PREFS,0).edit().putInt(COLOR,value).apply()}
    fun enabledFlow(context:Context):Flow<Boolean>{prepare(context);return enabled.asStateFlow()}
    fun isEnabled(context:Context):Boolean{prepare(context);return enabled.value}
    fun onMatched(context:Context,scriptId:String,keyCode:Int,pressType:String?,actionTypes:List<String>):Long {
        prepare(context);if(!enabled.value)return 0L
        val id=System.nanoTime();runId=id
        show(context,actionTypes.firstOrNull()?.replace('_',' ')?.replaceFirstChar { it.uppercase() } ?: "Running shortcut")
        return id
    }
    private fun show(context:Context,message:String) {
        main.post {
            if(!Settings.canDrawOverlays(context))return@post
            runCatching {
                val wm=context.getSystemService(WindowManager::class.java) ?: return@runCatching
                window=wm
                view?.let { runCatching { wm.removeView(it) } }
                val tv=TextView(context).apply {
                    text=message;setTextColor(Color.WHITE);textSize=13f
                    setPadding(22,12,22,12);gravity=Gravity.CENTER
                    background=GradientDrawable().apply { setColor(color(context));cornerRadius=48f }
                    alpha=0f;translationY=-12f
                }
                view=tv
                val type=if(android.os.Build.VERSION.SDK_INT>=26) LayoutParams.TYPE_APPLICATION_OVERLAY else LayoutParams.TYPE_PHONE
                val lp=LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT,type,LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCHABLE or LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply {
                    gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL;y=(context.resources.displayMetrics.density*42).toInt()
                }
                wm.addView(tv,lp);tv.animate().alpha(1f).translationY(0f).setDuration(180).start()
                main.postDelayed({tv.animate().alpha(0f).translationY(-10f).setDuration(180).withEndAction { runCatching { wm.removeView(tv) };if(view===tv)view=null }.start()},1800)
            }
        }
    }
    fun onRun(context:Context,record:RunRecord,appResults:List<Boolean?>,bridgeReport:List<Pair<String,Boolean>>?,runId:Long?=null) {
        if(runId!=null && this.runId!=runId)return
        val failed=record.actions.firstOrNull { !it.ok }
        val label=failed?.type?.replace('_',' ')?.replaceFirstChar { it.uppercase() }
            ?: record.actions.lastOrNull()?.type?.replace('_',' ')?.replaceFirstChar { it.uppercase() } ?: "Shortcut complete"
        show(context,if(failed==null) "✓ $label" else "✕ $label")
    }
    fun onBridgeFeedback(context:Context,trigger:BridgeTrigger)=Unit
    fun whatsNewRelease(versionCode:Long):WhatsNewRelease?=null
    @Composable fun Intro(themeMode:ThemeMode,onClose:()->Unit,onExplorePro:()->Unit) {
        Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
            Text("Key Capsule",style=MaterialTheme.typography.headlineMedium)
            Text("A compact animated status pill appears when a hardware-key shortcut runs and updates with its result.")
            Button(onClick=onClose){Text("Done")}
        }
    }
    @Composable fun Editor(savedKeyLabels:Map<Int,String>,themeMode:ThemeMode,onClose:()->Unit) {
        val context=androidx.compose.ui.platform.LocalContext.current
        var on by remember { mutableStateOf(isEnabled(context)) }
        var selected by remember { mutableIntStateOf(color(context)) }
        Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
            Text("Key Capsule",style=MaterialTheme.typography.headlineMedium)
            Text("Shows shortcut action and completion status in a floating capsule. Android's display-over-other-apps permission is required.")
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                Text("Enable capsule",Modifier.weight(1f));Switch(onCheckedChange={on=it;setEnabled(context,it)},checked=on)
            }
            Text("Capsule colour")
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) { colors.forEach { c ->
                Surface(onClick={selected=c;setColor(context,c)},shape=MaterialTheme.shapes.extraLarge,color=androidx.compose.ui.graphics.Color(c),modifier=Modifier.size(36.dp),border=if(selected==c) androidx.compose.foundation.BorderStroke(3.dp,MaterialTheme.colorScheme.onSurface) else null){}
            } }
            Button(onClick={context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}){Text("Allow display over other apps")}
            OutlinedButton(onClick=onClose){Text("Done")}
        }
    }
}