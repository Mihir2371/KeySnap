package com.example.mode

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.ui.scripts.ShortcutSettingsAction
import io.github.nicholasarda.keysnap.R
import com.example.data.*
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Device-local shortcut modes. Exactly one mode may be active at a time. */
object ModeHooks {
    const val AVAILABLE = true
    const val CYCLE_MODE = "cycle_mode"
    private const val PREFS = "keysnap_shortcut_modes"
    private const val MODES = "modes_json"
    private const val ACTIVE = "active_mode"
    data class Mode(val id:String,val name:String,val enabled:Boolean=true)
    private val state = MutableStateFlow<List<Mode>>(emptyList())
    private val active = MutableStateFlow<String?>(null)
    fun whatsNewFeatures(versionCode:Long):List<WhatsNewFeature> = emptyList()
    fun offered(type:String)=true
    fun requiresPro(type:String)=false
    fun allows(type:String,isPro:Boolean)=true
    fun hidesFromEditor(type:String,scriptId:String,scripts:List<ShortcutScript>,isPro:Boolean)=false
    fun cycleCountLocked(actionType:String,fieldKey:String,scripts:List<ShortcutScript>)=false
    fun alignCycleCount(actionType:String,params:Map<String,String>,scripts:List<ShortcutScript>)=params
    fun showsRunsIn(scriptId:String,scripts:List<ShortcutScript>,isPro:Boolean)=true
    fun withRunsIn(constraints:List<ScriptConstraint>,mode:Int?):List<ScriptConstraint> = constraints
    fun constraintsForNewShortcut(mode:Int?):List<ScriptConstraint> = active.value?.let { listOf(ScriptConstraint(ScriptConstraintCatalog.MODE_IS,mapOf("mode" to it))) }.orEmpty()
    fun noteViewedMode(mode:Int?)=Unit
    fun modeForNewShortcut(shortcutsPageVisible:Boolean):Int?=null
    fun offerRecordedKeys(keyCodes:List<Int>)=false
    fun modeCount(value:String?):Int=(value?.toIntOrNull()?:3).coerceIn(2,9)
    /** Reset the in-memory cache so tests and process-recreation paths reload persisted state. */
    fun forgetState(context:Context) {
        state.value=emptyList()
        active.value=null
    }
    fun ensureState(context:Context) {
        val p=context.applicationContext.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
        if(state.value.isNotEmpty()) return
        val raw=p.getString(MODES,null)
        val loaded=runCatching {
            org.json.JSONArray(raw ?: "[]").let { a -> (0 until a.length()).mapNotNull { i ->
                a.optJSONObject(i)?.let { o -> Mode(o.optString("id"),o.optString("name")).takeIf { it.id.isNotBlank() && it.name.isNotBlank() } }
            } }
        }.getOrDefault(emptyList())
        state.value=loaded
        active.value=p.getString(ACTIVE,null)?.takeIf { id -> loaded.any { it.id==id } }
    }
    private fun persist(context:Context) {
        val a=org.json.JSONArray()
        state.value.forEach { m -> a.put(org.json.JSONObject().put("id",m.id).put("name",m.name)) }
        context.applicationContext.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
            .putString(MODES,a.toString()).putString(ACTIVE,active.value).apply()
    }
    fun modes(context:Context):List<Mode>{ensureState(context);return state.value}
    fun activeMode(context:Context):Mode? {ensureState(context);return state.value.firstOrNull { it.id==active.value }}
    fun setActive(context:Context,id:String?) { ensureState(context); active.value=id?.takeIf { x -> state.value.any { it.id==x } }; persist(context) }
    fun upsert(context:Context,name:String,id:String?=null):String {
        ensureState(context); val clean=name.trim().take(32); require(clean.isNotEmpty())
        val key=id ?: UUID.randomUUID().toString()
        state.value=if(state.value.any { it.id==key }) state.value.map { if(it.id==key) it.copy(name=clean) else it }
            else state.value+Mode(key,clean)
        persist(context);return key
    }
    fun delete(context:Context,id:String) {ensureState(context);state.value=state.value.filterNot { it.id==id };if(active.value==id)active.value=null;persist(context)}
    fun matches(context:Context,expected:String?):Boolean {ensureState(context);return expected!=null && active.value==expected}
    suspend fun cycle(context:Context,params:Map<String,String>):Boolean {
        ensureState(context); val list=state.value; if(list.isEmpty())return false
        val next=(list.indexOfFirst { it.id==active.value }+1).mod(list.size)
        setActive(context,list[next].id);return true
    }
    suspend fun awaitPulseReservation()=Unit
    fun triggerFeedbackPause(actions:List<ScriptAction>,durationMs:Long)=0L
    fun showToast(context:Context,mode:Int)=Unit
    @Composable fun shortcutList(scripts:List<ShortcutScript>,isPro:Boolean,onUpsell:()->Unit,onUpdateScripts:(List<ShortcutScript>)->Unit,onDeleteScript:(String)->Unit,onNewScriptId:()->String,savedKeys:List<PhysicalKeyOption>,isRecordingKey:Boolean,onStartRecording:()->Unit,onCancelRecording:()->Unit,hapticDurationMs:Long,vibrateOnTrigger:Boolean):List<ShortcutScript> = scripts
    @Composable fun Manager() {
        val context=androidx.compose.ui.platform.LocalContext.current
        var refresh by remember { mutableIntStateOf(0) }
        var creating by remember { mutableStateOf(false) }
        var editing by remember { mutableStateOf<String?>(null) }
        var name by remember { mutableStateOf("") }
        val list=modes(context)
        val selected=activeMode(context)
        Column(verticalArrangement=Arrangement.spacedBy(8.dp),modifier=Modifier.fillMaxWidth()) {
            Text("Shortcut modes",style=MaterialTheme.typography.titleMedium)
            Text(selected?.let { "Active: ${it.name}" } ?: "No active mode",style=MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick={setActive(context,null);refresh++}) { Text("Turn off") }
                Button(onClick={creating=true;editing=null;name=""}) { Text("New mode") }
            }
            list.forEach { item ->
                Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()) {
                    RadioButton(selected=selected?.id==item.id,onClick={setActive(context,item.id);refresh++})
                    Text(item.name,Modifier.weight(1f))
                    TextButton(onClick={editing=item.id;name=item.name}) { Text("Rename") }
                    TextButton(onClick={delete(context,item.id);refresh++}) { Text("Delete") }
                }
            }
        }
        if(creating || editing!=null) AlertDialog(
            onDismissRequest={creating=false;editing=null},
            title={Text(if(creating) "Create mode" else "Rename mode")},
            text={TextField(value=name,onValueChange={name=it},singleLine=true,label={Text("Mode name")})},
            confirmButton={TextButton(onClick={
                if(name.isNotBlank()) upsert(context,name,editing)
                creating=false;editing=null;refresh++
            }){Text("Save")}},
            dismissButton={TextButton(onClick={creating=false;editing=null}){Text("Cancel")}}
        )
        refresh
    }
    @Composable fun ModesExplainer(onUnlock:()->Unit,onDismiss:()->Unit)=Unit
    @Composable fun LockedCycleCount(scripts:List<ShortcutScript>)=Unit
    @Composable fun MoveToMode(script:ShortcutScript,scripts:List<ShortcutScript>,isPro:Boolean,onChange:(Int?)->Unit,onUpsell:()->Unit,onOpen:()->Unit,onUpdateScripts:(List<ShortcutScript>)->Unit,onNewScriptId:()->String) {
        val context=androidx.compose.ui.platform.LocalContext.current
        var expanded by remember { mutableStateOf(false) }
        var refresh by remember { mutableIntStateOf(0) }
        val modes=modes(context)
        Column {
            ShortcutSettingsAction(label="Shortcut mode",icon=Icons.Outlined.SwapHoriz,proBadge=null,onClick={expanded=true})
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                DropdownMenuItem(text={Text("All modes")},onClick={
                    onUpdateScripts(scripts.map { if(it.id==script.id) it.copy(constraints=it.constraints.filterNot { c->c.type==ScriptConstraintCatalog.MODE_IS }) else it });expanded=false
                })
                modes.forEach { mode -> DropdownMenuItem(text={Text(mode.name)},onClick={
                    onUpdateScripts(scripts.map { if(it.id==script.id) it.copy(constraints=it.constraints.filterNot { c->c.type==ScriptConstraintCatalog.MODE_IS }+ScriptConstraint(ScriptConstraintCatalog.MODE_IS,mapOf("mode" to mode.id))) else it });expanded=false
                }) }
            }
        }
    }
    @Composable fun RunsInField(scriptId:String,constraints:List<ScriptConstraint>,scripts:List<ShortcutScript>,isPro:Boolean,onChange:(Int?)->Unit) = Unit
}