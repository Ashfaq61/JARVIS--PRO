package ai.jarvis.pro

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * TikTok settings companion. Uses Android Accessibility only after the user enables it.
 * The AI explains the current screen and proposes one exact visible control; the user
 * reviews and applies that control. Sensitive account/security/payment actions are never
 * executed automatically.
 */
@Composable
fun TikTokSettingsAssistantScreen(
    onAskAi: (String, (String) -> Unit) -> Unit,
    onSpeak: (String) -> Unit
) {
    var goal by remember { mutableStateOf("Meri TikTok privacy aur creator settings ko check karo.") }
    var screenText by remember { mutableStateOf("") }
    var advice by remember { mutableStateOf("") }
    var proposedLabel by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("TikTok khol kar Settings and privacy page par jayen.") }
    val groups = listOf(
        "Account & profile" to "Personal, Business, Organization account; profile name, bio, username, linked email/phone.",
        "Privacy & discoverability" to "Public/private account, suggested accounts, contacts sync, activity status, profile views, downloads, liked videos.",
        "Safety & security" to "Security Checkup, trusted devices, 2-step verification, passkeys, login alerts, blocked accounts. Never share password or OTP.",
        "Content preferences" to "For You feed refresh, Manage topics, keyword filters, Restricted Mode, language and accessibility.",
        "Comments & messages" to "Comment permissions, filters, keyword filters, DMs, read status, mentions, tags and message requests.",
        "Creation & publishing" to "Camera, effects, sounds, captions, auto-captions, drafts, audience, Duet, Stitch and post privacy.",
        "Creator tools & analytics" to "TikTok Studio, analytics, content performance, LIVE Center, creator resources and eligibility.",
        "LIVE & Battles" to "LIVE access, moderators, comment controls, gifts, subscriptions, LIVE events, Match/Battle invitations and safety.",
        "Monetization & promotion" to "Rewards/monetization eligibility, balance, payouts, Promote, Shop and commercial disclosure. Never authorize spending.",
        "Wellbeing & support" to "Screen time, break reminders, Family Pairing, report a problem, account status, violations and appeals."
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("TIKTOK SETTINGS AUTOPILOT", color = Color(0xFF22D3EE), fontWeight = FontWeight.Black, fontSize = 16.sp)
        Text("JARVIS screen ko read karke setting samjhayega, aapke goal ke mutabiq exact option dhoondega aur apply se pehle proposed action dikhayega.", color = Color(0xFF9BB0C8), fontSize = 12.sp)
        OutlinedTextField(goal, { goal = it }, Modifier.fillMaxWidth(), label = { Text("JARVIS ko kya karna hai?") }, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                screenText = JoyrideControlsService.readScreen()
                status = if (JoyrideControlsService.isEnabled()) "Screen read ho gayi." else "Accessibility service enable karein."
            }, modifier = Modifier.weight(1f)) { Text("Read TikTok screen") }
            OutlinedButton(onClick = {
                status = "TikTok app open karein, phir Settings and privacy tak jayen."
                try {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                } catch (_: Exception) {}
            }) { Text("Guide") }
        }
        if (screenText.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("CURRENT SCREEN TEXT", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(screenText.take(2500), fontSize = 11.sp)
                }
            }
            Button(enabled = !busy, onClick = {
                busy = true
                advice = ""
                proposedLabel = ""
                val prompt = """
You are JARVIS TikTok Settings expert. Explain the current TikTok screen in the user's language and help achieve this goal: $goal
Visible Android accessibility text:
$screenText
Return concise Urdu/Roman Urdu explanation and a safe next step. If one exact visible, non-sensitive setting row/button should be tapped next, add a final line exactly ACTION_LABEL: <exact visible text>. Do not propose clicks for password, OTP, 2FA, passkey, login/device removal, payment, payout, purchase, account deletion, appeal submission, or any irreversible action. For those, explain only and say user must handle it. Never invent a visible label. If no safe exact label exists, use ACTION_LABEL: NONE.
""".trimIndent()
                onAskAi(prompt) { result ->
                    advice = result
                    proposedLabel = result.lineSequence().firstOrNull { it.trim().startsWith("ACTION_LABEL:", true) }
                        ?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() && !it.equals("NONE", true) }.orEmpty()
                    busy = false
                    status = if (proposedLabel.isNotBlank()) "JARVIS ne safe next step suggest kiya hai. Apply dabane se pehle label check karein." else "Explanation ready. Koi safe automatic click propose nahi hua."
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Analyzing…" else "Explain & find next setting") }
        }
        if (advice.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("JARVIS EXPLANATION", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold)
                    Text(advice.substringBefore("ACTION_LABEL:"), fontSize = 13.sp)
                    if (proposedLabel.isNotBlank()) {
                        Divider()
                        Text("Proposed visible control: $proposedLabel", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Button(onClick = {
                            val ok = JoyrideControlsService.clickText(proposedLabel)
                            status = if (ok) "Tap sent. Dobara Read TikTok screen dabakar verify karein." else "Control nahi mila. Screen refresh/read karein."
                            if (ok) onSpeak("TikTok setting option tap kar diya. Ab screen verify kar raha hoon.")
                        }, modifier = Modifier.fillMaxWidth()) { Text("Apply this safe step") }
                    }
                    OutlinedButton(onClick = { onSpeak(advice.substringBefore("ACTION_LABEL:")) }) { Text("Speak explanation") }
                }
            }
        }
        Text("SETTINGS & FEATURES COVERAGE", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        groups.forEach { (title, detail) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(11.dp)) {
                    Text(title, fontWeight = FontWeight.Bold)
                    Text(detail, color = Color(0xFF9BB0C8), fontSize = 11.sp)
                }
            }
        }
        Text("Safety: JARVIS sirf screen par maujood exact visible option par aik step apply karta hai. Har action ke baad screen dobara read karke verify karein. Password/OTP, 2FA, payments, account deletion aur irreversible actions manual rahenge. TikTok ke menus account type, age, region aur app version ke mutabiq mukhtalif ho sakte hain.", color = Color(0xFF9BB0C8), fontSize = 11.sp)
        Text(status, color = Color(0xFF22D3EE), fontSize = 11.sp)
    }
}
