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

@Composable
fun TikTokSettingsAssistantScreen(
    onAskAi: (String, (String) -> Unit) -> Unit,
    onSpeak: (String) -> Unit,
    onTool: (String) -> Unit
) {
    var goal by remember { mutableStateOf("TikTok ko samjho aur meri request ke mutabiq safe kaam karo.") }
    var screenText by remember { mutableStateOf("") }
    var advice by remember { mutableStateOf("") }
    var proposedLabel by remember { mutableStateOf("") }
    var typedText by remember { mutableStateOf("") }
    var autoSafe by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("TikTok khol kar JARVIS Accessibility enable karein.") }

    val groups = listOf(
        "Home, For You & Following" to "Feed controls, recommendations, refresh, topic preferences, keyword filters, video controls, LIVE feed.",
        "Search & discovery" to "Search people, sounds, hashtags, videos, topics; open results and explore trends.",
        "Profile & account" to "Profile editing, username, bio, links, account type, linked email/phone and account status.",
        "Privacy & safety" to "Public/private, visibility, downloads, comments, mentions, tags, blocked accounts, activity and profile views.",
        "Messages & social" to "Direct messages, requests, read status, friends, following/followers, contacts and suggested accounts.",
        "Video creation & editing" to "Record/upload, camera, effects, filters, sounds, trim, text, captions, cover, drafts, audience and post settings.",
        "Creator tools & analytics" to "TikTok Studio, views, reach, retention, engagement, followers, content insights and creator resources.",
        "LIVE & Battles" to "LIVE access, events, moderators, comment controls, gifts, subscriptions, co-host, Match/Battle and safety.",
        "Shop & monetization" to "Shop discovery, creator/affiliate features, rewards, eligibility, balance, payouts and Promote. Spending/payout actions need approval.",
        "Wellbeing, family & support" to "Screen time, break reminders, Family Pairing, report a problem, violations, appeals and help center."
    )

    fun isSensitive(label: String): Boolean {
        val s = label.lowercase()
        val blocked = listOf("password", "passcode", "otp", "verification code", "2-step", "two-step", "2fa",
            "passkey", "log out", "logout", "remove device", "delete account", "deactivate account",
            "payment", "payout", "withdraw", "buy", "purchase", "promote", "recharge", "coins",
            "appeal", "submit report", "report account", "privacy", "private account", "public account")
        return blocked.any { s.contains(it) }
    }

    fun refreshScreen(message: String = "Screen dobara read karne ke liye button dabayen.") {
        screenText = JoyrideControlsService.readScreen()
        status = if (JoyrideControlsService.isEnabled()) message else "Android Settings mein JARVIS Accessibility enable karein."
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("TIKTOK FULL ASSISTANT", color = Color(0xFF22D3EE), fontWeight = FontWeight.Black, fontSize = 17.sp)
        Text("JARVIS visible TikTok screen ko read karega, feature samjhayega aur aapke goal ke liye screen par available actions perform karega. Menus region, age, account type aur app version se badal sakte hain.", color = Color(0xFF9BB0C8), fontSize = 12.sp)
        OutlinedTextField(goal, { goal = it }, Modifier.fillMaxWidth(), label = { Text("Aapka command") }, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { refreshScreen("TikTok screen read ho gayi.") }, modifier = Modifier.weight(1f)) { Text("Read screen") }
            OutlinedButton(onClick = { onTool("screen") }) { Text("AI screenshot") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val ok = JoyrideControlsService.scroll(true)
                status = if (ok) "Neeche scroll action bhej diya. Screen dobara read karein." else "Scroll nahi hua. TikTok screen par scrollable area khol kar dobara try karein."
            }, modifier = Modifier.weight(1f)) { Text("Scroll down") }
            OutlinedButton(onClick = {
                val ok = JoyrideControlsService.scroll(false)
                status = if (ok) "Upar scroll action bhej diya. Screen dobara read karein." else "Scroll nahi hua. TikTok screen par scrollable area khol kar dobara try karein."
            }, modifier = Modifier.weight(1f)) { Text("Scroll up") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val ok = JoyrideControlsService.perform(JoyrideControlsService.ACTION_BACK)
                status = if (ok) "Android Back action bhej diya." else "Back action available nahi. Accessibility enable karein."
            }, modifier = Modifier.weight(1f)) { Text("Back") }
            OutlinedButton(onClick = {
                val ok = JoyrideControlsService.perform(JoyrideControlsService.ACTION_HOME)
                status = if (ok) "Android Home action bhej diya." else "Home action available nahi. Accessibility enable karein."
            }, modifier = Modifier.weight(1f)) { Text("Home") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("up", "down", "left", "right").forEach { dir ->
                OutlinedButton(onClick = {
                    val ok = JoyrideControlsService.swipe(dir)
                    status = if (ok) "Swipe $dir bhej diya. Screen dobara read karein." else "Swipe send nahi hua. Accessibility permission check karein."
                }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 3.dp)) {
                    Text(dir.replaceFirstChar { it.uppercase() }, fontSize = 10.sp)
                }
            }
        }
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Checkbox(checked = autoSafe, onCheckedChange = { autoSafe = it })
            Column {
                Text("Auto-apply low-risk steps", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Only exact visible labels; sensitive settings always need manual approval.", color = Color(0xFF9BB0C8), fontSize = 10.sp)
            }
        }
        if (screenText.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("SCREEN CONTENT", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text(screenText.take(3500), fontSize = 11.sp)
                }
            }
            Button(enabled = !busy, onClick = {
                busy = true
                advice = ""
                proposedLabel = ""
                val prompt = """
You are JARVIS, a capable TikTok app guide and Android accessibility operator. User request: $goal
Current visible UI accessibility tree:
$screenText
Understand which TikTok area the user is in (feed, profile, search, creation, inbox, LIVE, Studio, settings, Shop or other). Explain what the screen does and the best next step in Roman Urdu/Urdu. If the user's goal can be advanced by tapping ONE exact visible, enabled, non-sensitive control, append exactly ACTION_LABEL: <verbatim visible label>. Do not invent labels or use hidden/deep links. Do not click passwords, OTPs, passkeys, 2FA, logout, device removal, account deletion, privacy visibility, payments, payouts, purchases, Promote/coins, appeals or final submissions. If no safe visible next step, write ACTION_LABEL: NONE. Never claim an action was completed unless it has actually been executed.
""".trimIndent()
                onAskAi(prompt) { result ->
                    advice = result
                    proposedLabel = result.lineSequence().firstOrNull { it.trim().startsWith("ACTION_LABEL:", true) }
                        ?.substringAfter(":")?.trim()?.takeIf { it.isNotBlank() && !it.equals("NONE", true) }.orEmpty()
                    busy = false
                    if (proposedLabel.isNotBlank() && autoSafe && !isSensitive(proposedLabel)) {
                        val ok = JoyrideControlsService.clickText(proposedLabel)
                        status = if (ok) "Safe step execute kiya: $proposedLabel. Ab screen verify karein." else "Suggested control current screen par nahi mila."
                    } else {
                        status = if (proposedLabel.isNotBlank()) "Next step ready. Label check karke Apply karein." else "Screen explanation ready; koi safe visible action nahi mila."
                    }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "TikTok ko samajh raha hai…" else "Understand & do next step") }
        }
        if (advice.isNotBlank()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("JARVIS ANALYSIS", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold)
                    Text(advice.substringBefore("ACTION_LABEL:"), fontSize = 13.sp)
                    if (proposedLabel.isNotBlank()) {
                        Divider()
                        Text("Suggested control: $proposedLabel", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        val sensitive = isSensitive(proposedLabel)
                        if (sensitive) Text("Sensitive action: JARVIS isay khud execute nahi karega. TikTok mein aap khud review karein.", color = Color(0xFFFFB86B), fontSize = 11.sp)
                        else Button(onClick = {
                            val ok = JoyrideControlsService.clickText(proposedLabel)
                            status = if (ok) "Tap sent: $proposedLabel. Ab Read screen se verify karein." else "Control nahi mila. Screen dobara read karein."
                            if (ok) onSpeak("TikTok par agla step perform kar diya. Ab result verify karein.")
                        }, modifier = Modifier.fillMaxWidth()) { Text("Apply suggested step") }
                    }
                    OutlinedButton(onClick = { onSpeak(advice.substringBefore("ACTION_LABEL:")) }) { Text("Speak explanation") }
                }
            }
        }
        Text("TEXT ENTRY", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        OutlinedTextField(typedText, { typedText = it }, Modifier.fillMaxWidth(), label = { Text("Caption / comment / search text") }, minLines = 2)
        OutlinedButton(onClick = {
            val ok = JoyrideControlsService.typeText(typedText)
            status = if (ok) "Text focused field mein enter ho gaya. Post/Send aap khud review karke karein." else "Pehle TikTok ka editable field select karein."
        }, modifier = Modifier.fillMaxWidth(), enabled = typedText.isNotBlank()) { Text("Type into focused field") }

        Text("TIKTOK FEATURE MAP", color = Color(0xFF22D3EE), fontWeight = FontWeight.Bold, fontSize = 11.sp)
        groups.forEach { (title, detail) ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(11.dp)) {
                    Text(title, fontWeight = FontWeight.Bold)
                    Text(detail, color = Color(0xFF9BB0C8), fontSize = 11.sp)
                }
            }
        }
        Text("Important: JARVIS app UI ko accessibility se operate karta hai; har feature TikTok account par available nahi hota. TikTok ke official APIs har in-app action ko third-party apps ke liye expose nahi karte. Auto mode sirf low-risk, visible UI taps ke liye hai. Passwords, login protection, account visibility, payments, purchases, payouts, appeals aur irreversible actions manual rahenge. LIVE posting/gifts ya monetization bypass nahi kiya jata.", color = Color(0xFF9BB0C8), fontSize = 11.sp)
        Text(status, color = Color(0xFF22D3EE), fontSize = 11.sp)
    }
}
