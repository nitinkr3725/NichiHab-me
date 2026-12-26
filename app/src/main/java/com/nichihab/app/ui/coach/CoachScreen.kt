package com.nichihab.app.ui.coach
import android.app.admin.DevicePolicyManager
import android.content.*
import android.provider.Settings
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.hilt.navigation.compose.hiltViewModel
import com.nichihab.app.service.NichiHabDeviceAdminReceiver

private val Obsidian = Color(0xFF07070D); private val GlassBg = Color(0xFF131324); private val GlassBorder = Color(0xFF282848)
private val Cyan = Color(0xFF00E5FF); private val Violet = Color(0xFFA855F7); private val Mint = Color(0xFF22C55E); private val Gold = Color(0xFFFFB020); private val Coral = Color(0xFFFF4D6D)

@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = GlassBg, border = BorderStroke(1.dp, GlassBorder)) { Column(Modifier.padding(16.dp), content = content) }
}

@Composable
fun CoachScreen(vm: CoachViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsState(); val pomo by vm.pomo.collectAsState(); val ctx = LocalContext.current; val haptic = LocalHapticFeedback.current
    var tab by remember { mutableIntStateOf(0) }; var selectedMins by remember { mutableIntStateOf(25) }
    Column(Modifier.fillMaxSize().background(Obsidian).statusBarsPadding().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(GlassBg).border(1.dp, GlassBorder, RoundedCornerShape(16.dp)).padding(4.dp)) {
            listOf("Focus", "AI Coach", "Shield").forEachIndexed { idx, label ->
                val sel = tab == idx
                Box(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (sel) Brush.horizontalGradient(listOf(Cyan.copy(0.22f), Violet.copy(0.22f))) else SolidColor(Color.Transparent))
                    .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); tab = idx; if (idx == 2) vm.refreshControls() }.padding(vertical = 10.dp), Alignment.Center) {
                    Text(label, color = if (sel) Color.White else Color(0xFF9CA3C7), fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
                }
            }
        }
        if (ui.statusNote.isNotBlank()) Text(ui.statusNote, color = Cyan, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        when (tab) {
            0 -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
                item { GlassCard {
                    Text(if (pomo.isBreak) "BREAK" else "DEEP FOCUS", color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text("%02d:%02d".format(pomo.remainingSec / 60, pomo.remainingSec % 60), color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.ExtraBold)
                    LinearProgressIndicator(progress = { (1f - pomo.remainingSec.toFloat() / pomo.totalSec.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = Cyan, trackColor = Color(0xFF23233E))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(15, 25, 50).forEach { m -> FilterChip(selected = selectedMins == m, onClick = { selectedMins = m; if (!pomo.isRunning) vm.resetPomo(m) }, label = { Text("${m}m") }) } }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); if (pomo.isRunning) vm.pausePomo() else vm.startPomo(selectedMins) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Obsidian)) { Text(if (pomo.isRunning) "Pause" else "Start Focus", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { vm.resetPomo(selectedMins) }, shape = RoundedCornerShape(14.dp)) { Text("Reset", color = Color.White) }
                    }
                } }
                item { GlassCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                        Column { Text("3-HOUR STREAK", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold); Text("${ui.todayFocusMins} / 180 min", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                        Column(horizontalAlignment = Alignment.End) { Text("🔥 ${ui.streakDays}d streak", color = Mint, fontWeight = FontWeight.Bold); Text("Best: ${ui.bestStreak}d", color = Color(0xFF9CA3C7), fontSize = 12.sp) }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { (ui.todayFocusMins / 180f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = Mint, trackColor = Color(0xFF23233E))
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().height(76.dp), Arrangement.SpaceEvenly, Alignment.Bottom) {
                        val maxM = (ui.last7Days.maxOfOrNull { it.second } ?: 60).coerceAtLeast(60)
                        ui.last7Days.forEach { (d, m) -> Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.width(18.dp).height((50f * m / maxM).coerceAtLeast(4f).dp).clip(RoundedCornerShape(6.dp)).background(Brush.verticalGradient(listOf(Cyan, Violet)))); Text(d.take(2), color = Color(0xFF9CA3C7), fontSize = 10.sp) } }
                    }
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { tab = 1; vm.sendMessage("Review my 7-day focus stats and give me 3 quick wins for today.") }) { Text("✨ AI Progress Review →", color = Cyan) }
                } }
                item { GlassCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("SCREEN TIME (${ui.totalScreenMins}m)", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold); IconButton(onClick = { vm.refreshScreenTime() }) { Icon(Icons.Filled.Refresh, null, tint = Cyan) } }
                    if (ui.needsUsagePerm) Button(onClick = { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("Grant Usage Access") }
                    else ui.screenTimeApps.forEach { app -> Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Text("${app.name} · ${app.mins}m", color = Color.White, fontSize = 14.sp); FilledTonalButton(onClick = { vm.blockApp(app.pkg, app.name) }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp)) { Text("Block", color = Coral, fontSize = 12.sp) } } }
                } }
            }
            1 -> {
                var input by remember { mutableStateOf("") }
                Column(Modifier.fillMaxSize().padding(bottom = 86.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("Plan 3h focus", "I'm distracted", "Add study task").forEach { chip -> AssistChip(onClick = { vm.sendMessage(chip) }, label = { Text(chip, color = Cyan, fontSize = 12.sp) }) } }
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { items(ui.messages) { m -> Box(Modifier.fillMaxWidth(), if (m.isUser) Alignment.CenterEnd else Alignment.CenterStart) { Surface(shape = RoundedCornerShape(18.dp), color = if (m.isUser) Cyan.copy(0.2f) else GlassBg, border = BorderStroke(1.dp, if (m.isUser) Cyan else GlassBorder)) { Text(m.text, color = Color.White, fontSize = 14.sp, modifier = Modifier.padding(12.dp)) } } } }
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = input, onValueChange = { input = it }, placeholder = { Text("Ask AI Coach...") }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp), singleLine = true)
                        Spacer(Modifier.width(8.dp)); IconButton(onClick = { vm.sendMessage(input); input = "" }, enabled = !ui.isLoading) { Icon(Icons.Filled.Send, null, tint = Cyan) }
                    }
                }
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 96.dp)) {
                item { GlassCard {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Column { Text("REELS & SHORTS SHIELD", color = Coral, fontSize = 11.sp, fontWeight = FontWeight.Bold); Text("Blocked today: ${ui.reelsBlockedToday}", color = Color.White, fontWeight = FontWeight.Bold) }; Switch(checked = ui.reelsEnabled, onCheckedChange = { vm.toggleReels(it) }) }
                    Text("Blocks YouTube Shorts, Instagram/FB Reels, Spotlight, TikTok & browser shorts.", color = Color(0xFF9CA3C7), fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp)); OutlinedButton(onClick = { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text("Open Accessibility Settings", color = Cyan) }
                } }
                item { GlassCard {
                    Text("SMART UNINSTALL LOCK", color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(if (ui.isAdminActive) "Active (blocks uninstall during Focus)" else "Inactive", color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    if (!ui.isAdminActive) Button(onClick = { ctx.startActivity(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply { putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, ComponentName(ctx, NichiHabDeviceAdminReceiver::class.java)); addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }) }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Obsidian)) { Text("Enable Smart Lock", fontWeight = FontWeight.Bold) }
                    else OutlinedButton(onClick = { vm.disableAdminOffFocus() }) { Text("Disable Lock (Off-Focus Only)", color = Coral) }
                } }
                item { var keyTxt by remember(ui.apiKey) { mutableStateOf(ui.apiKey) }; GlassCard {
                    Text("CUSTOM GEMINI API KEY", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.Bold); Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = keyTxt, onValueChange = { keyTxt = it }, placeholder = { Text("Paste AIza... key (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Spacer(Modifier.height(8.dp)); Button(onClick = { vm.saveApiKey(keyTxt) }, colors = ButtonDefaults.buttonColors(containerColor = Violet)) { Text("Save Key") }
                } }
            }
        }
    }
}
