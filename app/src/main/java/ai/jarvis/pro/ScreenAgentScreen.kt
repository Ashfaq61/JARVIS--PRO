package ai.jarvis.pro

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ScreenAgentScreen(onAskAi:(String,(String)->Unit)->Unit, onSpeak:(String)->Unit, onVisionScreen:()->Unit) {
    val context= LocalContext.current
    var target by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    var screen by remember { mutableStateOf("") }
    var advice by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Accessibility permission required.") }
    var busy by remember { mutableStateOf(false) }
    val enabled=JoyrideControlsService.isEnabled()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Text("JARVIS SCREEN AGENT", color=Color(0xFF22D3EE), fontWeight=FontWeight.Black, fontSize=17.sp)
        Text("Reads visible UI text locally; sends it to AI only when you choose Ask AI. Actions require your tap.", color=Color(0xFF9BB0C8), fontSize=12.sp)
        Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF0B1728))) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(if(enabled) "ACCESSIBILITY ENABLED" else "ACCESSIBILITY DISABLED", color=if(enabled) Color(0xFF39D98A) else Color(0xFFFFC266), fontWeight=FontWeight.Bold)
                Button(onClick={context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}, modifier=Modifier.fillMaxWidth()) { Text("Enable JARVIS Accessibility") }
                OutlinedButton(onClick={screen=JoyrideControlsService.readScreen();status="Screen read locally."}, enabled=enabled, modifier=Modifier.fillMaxWidth()) { Text("Read screen text") }
                OutlinedButton(onClick=onVisionScreen, modifier=Modifier.fillMaxWidth()) { Text("Visual screenshot analysis (Android permission)") }
                OutlinedButton(onClick={
                    screen=JoyrideControlsService.readScreen()
                    if(enabled && !busy) { busy=true; onAskAi("Analyze this Android screen. Reply in the user's language with what is visible and the safest next step. Do not claim to take actions.\nSCREEN TEXT:\n$screen") { advice=it;busy=false;status="AI advice ready; actions remain manual." } }
                }, enabled=enabled && !busy, modifier=Modifier.fillMaxWidth()) { Text(if(busy) "Analyzing…" else "Ask AI to understand screen") }
            }
        }
        OutlinedTextField(target,{target=it},label={Text("Visible button / text label")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        Button(onClick={status=if(JoyrideControlsService.clickText(target)) "Clicked: $target" else "Could not click that label."},enabled=enabled && target.isNotBlank(),modifier=Modifier.fillMaxWidth()) { Text("Click matching text") }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick={status=if(JoyrideControlsService.scroll(false)) "Scrolled up." else "Scroll failed."},enabled=enabled,modifier=Modifier.weight(1f)) { Text("Scroll up") }
            OutlinedButton(onClick={status=if(JoyrideControlsService.scroll(true)) "Scrolled down." else "Scroll failed."},enabled=enabled,modifier=Modifier.weight(1f)) { Text("Scroll down") }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf("up","down","left","right").forEach { dir -> OutlinedButton(onClick={status=if(JoyrideControlsService.swipe(dir)) "Swiped $dir." else "Swipe failed."},enabled=enabled,modifier=Modifier.weight(1f)) { Text(dir.replaceFirstChar{it.uppercase()}) } }
        }
        OutlinedTextField(typed,{typed=it},label={Text("Text to type into focused field")},modifier=Modifier.fillMaxWidth(),minLines=2)
        Button(onClick={status=if(JoyrideControlsService.typeText(typed)) "Text entered." else "Focus an editable non-password field first."},enabled=enabled && typed.isNotEmpty(),modifier=Modifier.fillMaxWidth()) { Text("Type text") }
        if(advice.isNotBlank()) Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF0B1728))) {
            Column(Modifier.padding(12.dp)) { Text("AI SCREEN ADVICE",color=Color(0xFF22D3EE),fontWeight=FontWeight.Bold); Text(advice,color=Color.White); TextButton(onClick={onSpeak(advice)}){Text("Speak")} }
        }
        if(screen.isNotBlank()) Text(screen,color=Color(0xFFCBD5E1),fontSize=11.sp,modifier=Modifier.fillMaxWidth().background(Color(0xFF0B1728),RoundedCornerShape(12.dp)).padding(10.dp))
        Text(status,color=Color(0xFF9BB0C8),fontSize=11.sp)
    }
}