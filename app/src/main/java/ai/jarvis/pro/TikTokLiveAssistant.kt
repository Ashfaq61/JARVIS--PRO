package ai.jarvis.pro

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val LivePanel = Color(0xFF0B1728)
private val LiveAccent = Color(0xFF22D3EE)
private val LiveMuted = Color(0xFF9BB0C8)

/**
 * TikTok LIVE companion. This first milestone provides a host coach and AI reply-draft
 * workflow. It deliberately does not scrape TikTok or auto-post comments: TikTok does
 * not expose a generally available official Android API for third-party LIVE comments.
 */
@Composable
fun TikTokLiveAssistantScreen(
    onAskAi: (String, (String) -> Unit) -> Unit,
    onSpeak: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var mode by remember { mutableStateOf("Host") }
    var comment by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("Welcome viewers and answer questions in a friendly way.") }
    var reply by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready — open TikTok LIVE, then paste a comment here for AI help.") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("TIKTOK LIVE ASSISTANT", color = LiveAccent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Text(
            "Host coaching + AI comment-reply drafts. JARVIS will not post anything to TikTok without your action.",
            color = LiveMuted, fontSize = 12.sp
        )
        Card(colors = CardDefaults.cardColors(containerColor = LivePanel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ASSISTANT MODE", color = LiveAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == "Host", onClick = { mode = "Host" }, label = { Text("Host coach") })
                    FilterChip(selected = mode == "Auto", onClick = { mode = "Auto" }, label = { Text("Auto-reply drafts") })
                }
                Text(
                    if (mode == "Host") "Host coach: prepare talking points, greetings and answers for your LIVE."
                    else "Auto-reply drafts: create fast suggested replies for incoming comments. Review and send them yourself.",
                    color = LiveMuted, fontSize = 12.sp
                )
            }
        }
        OutlinedTextField(
            value = topic, onValueChange = { topic = it },
            label = { Text("LIVE topic / host instructions") },
            modifier = Modifier.fillMaxWidth(), minLines = 2
        )
        OutlinedTextField(
            value = comment, onValueChange = { comment = it },
            label = { Text(if (mode == "Host") "Viewer question or comment" else "Paste incoming LIVE comment") },
            modifier = Modifier.fillMaxWidth(), minLines = 3
        )
        Button(
            onClick = {
                val input = comment.trim()
                if (input.isNotEmpty() && !busy) {
                    busy = true
                    reply = ""
                    val instruction = if (mode == "Host") {
                        "You are JARVIS, a concise TikTok LIVE host coach. LIVE topic/instructions: $topic. Viewer comment/question: $input. Give the host a natural spoken answer in friendly Pakistani Urdu mixed with simple English where useful. Keep it under 2 short sentences. Do not claim gifts, giveaways, products, or facts that are not provided."
                    } else {
                        "You are JARVIS moderating a TikTok LIVE comment queue. Context: $topic. Incoming comment: $input. Draft one short, friendly Pakistani Urdu/English response. If abusive, spam, scam, personal data, or unsafe, recommend ignoring/reporting instead of engaging. Never request passwords, OTPs, payments, or private information. Return only the suggested reply or 'IGNORE: reason'. This is a draft for human approval, not an instruction to post."
                    }
                    onAskAi(instruction) { result ->
                        reply = result
                        busy = false
                        status = if (mode == "Host") "Host response ready." else "Reply draft ready — review before sending."
                    }
                } else if (input.isEmpty()) status = "Pehle viewer ka comment ya sawal paste karein."
            },
            enabled = !busy, modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "Generating…" else if (mode == "Host") "Create host response" else "Draft comment reply") }

        if (reply.isNotBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = LivePanel), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (mode == "Host") "HOST COACH RESPONSE" else "PENDING REPLY — REVIEW FIRST", color = LiveAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(reply, color = Color.White, fontSize = 14.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { clipboard.setText(AnnotatedString(reply)); status = "Reply copied. TikTok mein khud paste karein." }) { Text("Copy reply") }
                        OutlinedButton(onClick = { onSpeak(reply) }) { Text("Speak") }
                    }
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = LivePanel), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TIKTOK LIVE", color = LiveAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Open TikTok LIVE manually. The first version uses a paste-in comment workflow; live comment reading and safe in-app automation need a supported, policy-compliant integration and device testing.", color = LiveMuted, fontSize = 12.sp)
                Button(onClick = {
                    val launch = context.packageManager.getLaunchIntentForPackage("com.zhiliaoapp.musically")
                    try {
                        if (launch != null) context.startActivity(launch)
                        else context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tiktok.com/live")))
                    } catch (_: Exception) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.tiktok.com/live")))
                    }
                    status = "TikTok opened. Start LIVE in TikTok, then return to JARVIS for assistance."
                }, modifier = Modifier.fillMaxWidth()) { Text("Open TikTok") }
            }
        }
        Text(status, color = LiveMuted, fontSize = 11.sp)
    }
}
