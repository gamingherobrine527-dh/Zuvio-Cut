package com.example.ui.zuvio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.UserAiKeyConfig
import com.example.ui.theme.ZuvioBorder
import com.example.ui.theme.ZuvioCharcoal
import com.example.ui.theme.ZuvioCrimson
import com.example.ui.theme.ZuvioCrimsonBright
import com.example.ui.theme.ZuvioCyan
import com.example.ui.theme.ZuvioElevated
import com.example.ui.theme.ZuvioObsidian
import com.example.ui.theme.ZuvioSilver
import com.example.ui.theme.ZuvioSilverMuted

/**
 * Reusable "User API Keys (BYOK) & AI JSON" card shown inside BOTH AI Lab and Profile → Extensions.
 * Keys and AI JSON URLs are saved strictly on the user's local device (zero login, zero developer key).
 */
@Composable
fun UserByokAndAiJsonCard(
    userAiKeys: UserAiKeyConfig,
    activeJsonEndpointsCount: Int,
    onSaveKeys: (UserAiKeyConfig) -> Unit,
    onClearKeys: () -> Unit,
    onQuickAddAiJsonUrl: (name: String, url: String) -> Unit,
    initiallyExpanded: Boolean = false,
    testTagPrefix: String = "byok",
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(initiallyExpanded || !userAiKeys.hasAnyKey && activeJsonEndpointsCount == 0) }
    var geminiDraft by remember(userAiKeys.geminiApiKey) { mutableStateOf(userAiKeys.geminiApiKey) }
    var openAiDraft by remember(userAiKeys.openAiApiKey) { mutableStateOf(userAiKeys.openAiApiKey) }
    var baseUrlDraft by remember(userAiKeys.customBaseUrl) { mutableStateOf(userAiKeys.customBaseUrl) }
    var modelDraft by remember(userAiKeys.customModel) { mutableStateOf(userAiKeys.customModel) }
    var quickJsonName by remember { mutableStateOf("") }
    var quickJsonUrl by remember { mutableStateOf("") }
    var showGeminiKey by remember { mutableStateOf(false) }
    var showOpenAiKey by remember { mutableStateOf(false) }

    LaunchedEffect(userAiKeys) {
        geminiDraft = userAiKeys.geminiApiKey
        openAiDraft = userAiKeys.openAiApiKey
        baseUrlDraft = userAiKeys.customBaseUrl
        modelDraft = userAiKeys.customModel
    }

    val statusText = buildString {
        val parts = mutableListOf<String>()
        if (userAiKeys.hasGeminiKey) parts.add("Gemini BYOK")
        if (userAiKeys.hasOpenAiKey) parts.add("OpenAI BYOK")
        if (activeJsonEndpointsCount > 0) parts.add("$activeJsonEndpointsCount AI JSON")
        if (parts.isEmpty()) append("Not configured yet • Offline TTS ready")
        else append(parts.joinToString(" • "))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_card"),
        shape = RoundedCornerShape(16.dp),
        color = ZuvioCharcoal,
        border = BorderStroke(
            1.dp,
            if (userAiKeys.hasAnyKey || activeJsonEndpointsCount > 0) ZuvioCyan.copy(alpha = 0.5f) else ZuvioCrimson.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .testTag("${testTagPrefix}_toggle_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(ZuvioCyan.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(
                            text = "User API Keys (BYOK) & AI JSON",
                            style = MaterialTheme.typography.titleSmall,
                            color = ZuvioSilver,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (userAiKeys.hasAnyKey || activeJsonEndpointsCount > 0) ZuvioCyan else ZuvioSilverMuted
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = ZuvioSilverMuted
                )
            }

            if (expanded) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ZuvioObsidian,
                    border = BorderStroke(1.dp, ZuvioBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(16.dp))
                        Text(
                            text = "No developer-shared key or login. Paste your own API key(s) or AI JSON URL — saved strictly on this device.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ZuvioSilverMuted
                        )
                    }
                }

                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ZuvioCyan,
                    unfocusedBorderColor = ZuvioBorder,
                    focusedTextColor = ZuvioSilver,
                    unfocusedTextColor = ZuvioSilver
                )

                OutlinedTextField(
                    value = geminiDraft,
                    onValueChange = { geminiDraft = it },
                    label = { Text("Your Gemini API Key (optional)") },
                    placeholder = { Text("AIza...") },
                    singleLine = true,
                    visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGeminiKey = !showGeminiKey }) {
                            Icon(
                                imageVector = if (showGeminiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = ZuvioSilverMuted
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_gemini_key_input")
                )

                OutlinedTextField(
                    value = openAiDraft,
                    onValueChange = { openAiDraft = it },
                    label = { Text("Your OpenAI / OpenRouter / Groq Key (optional)") },
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    visualTransformation = if (showOpenAiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showOpenAiKey = !showOpenAiKey }) {
                            Icon(
                                imageVector = if (showOpenAiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle visibility",
                                tint = ZuvioSilverMuted
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${testTagPrefix}_openai_key_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = baseUrlDraft,
                        onValueChange = { baseUrlDraft = it },
                        label = { Text("Custom Base URL") },
                        placeholder = { Text("https://api.openai.com/v1") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = modelDraft,
                        onValueChange = { modelDraft = it },
                        label = { Text("Model") },
                        placeholder = { Text("gemini-2.5-flash") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(0.9f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onSaveKeys(
                                UserAiKeyConfig(
                                    geminiApiKey = geminiDraft.trim(),
                                    openAiApiKey = openAiDraft.trim(),
                                    customBaseUrl = baseUrlDraft.trim(),
                                    customModel = modelDraft.trim()
                                )
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ZuvioCrimson),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("${testTagPrefix}_save_keys_button")
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Keys Locally", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    if (userAiKeys.hasAnyKey) {
                        OutlinedButton(
                            onClick = {
                                geminiDraft = ""
                                openAiDraft = ""
                                baseUrlDraft = ""
                                modelDraft = ""
                                onClearKeys()
                            },
                            border = BorderStroke(1.dp, ZuvioBorder),
                            modifier = Modifier
                                .height(44.dp)
                                .testTag("${testTagPrefix}_clear_keys_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear keys", tint = ZuvioCrimsonBright, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                HorizontalDivider(color = ZuvioBorder)

                // Quick AI JSON URL Connector
                Text(
                    text = "Quick Add AI JSON URL (2 MB max, auto-enabled)",
                    style = MaterialTheme.typography.labelMedium,
                    color = ZuvioCyan,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickJsonName,
                        onValueChange = { quickJsonName = it },
                        label = { Text("Pack Name") },
                        placeholder = { Text("My AI Pack") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(0.75f)
                    )
                    OutlinedTextField(
                        value = quickJsonUrl,
                        onValueChange = { quickJsonUrl = it },
                        label = { Text("AI JSON URL") },
                        placeholder = { Text("https://.../ai.json") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .weight(1.25f)
                            .testTag("${testTagPrefix}_quick_json_url_input")
                    )
                }
                OutlinedButton(
                    onClick = {
                        if (quickJsonUrl.isNotBlank()) {
                            onQuickAddAiJsonUrl(
                                quickJsonName.ifBlank { "Custom AI JSON" },
                                quickJsonUrl.trim()
                            )
                            quickJsonName = ""
                            quickJsonUrl = ""
                        }
                    },
                    enabled = quickJsonUrl.isNotBlank(),
                    border = BorderStroke(1.dp, ZuvioCyan.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .testTag("${testTagPrefix}_add_json_url_button")
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, tint = ZuvioCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Connect AI JSON URL", color = ZuvioCyan, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
