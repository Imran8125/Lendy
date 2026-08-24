package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.speech.VoiceRecognizerHelper
import com.example.speech.VoiceState
import com.example.ui.theme.BorderHeavy
import com.example.ui.theme.DueRed
import com.example.ui.theme.DueRedContainer
import com.example.ui.theme.OnPrimary
import com.example.ui.theme.OnSurface
import com.example.ui.theme.OnSurfaceVariant
import com.example.ui.theme.Primary
import com.example.ui.theme.SurfaceContainer
import com.example.ui.theme.SurfaceLowest

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoiceAssistantOverlay(
    voiceRecognizer: VoiceRecognizerHelper,
    onDismiss: () -> Unit,
    onSimulateCommand: (String) -> Unit
) {
    val voiceState by voiceRecognizer.voiceState.collectAsState()
    val soundLevel by voiceRecognizer.soundLevel.collectAsState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SurfaceContainer,
        modifier = Modifier.testTag("voice_assistant_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Lendy Assistant",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = OnSurface
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_voice_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Voice Assistant",
                        tint = OnSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Animated Mic Center Visual
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(160.dp)
            ) {
                if (voiceState is VoiceState.Listening || voiceState is VoiceState.Transcribing) {
                    Box(
                        modifier = Modifier
                            .size(140.dp)
                            .scale(pulseScale + (soundLevel * 0.4f))
                            .background(Primary.copy(alpha = 0.2f), CircleShape)
                    )
                    Box(
                        modifier = Modifier
                            .size(110.dp)
                            .scale(1.1f + (soundLevel * 0.3f))
                            .background(Primary.copy(alpha = 0.35f), CircleShape)
                    )
                }

                // Inner circle
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .shadow(elevation = 8.dp, shape = CircleShape)
                        .border(width = 2.dp, color = BorderHeavy, shape = CircleShape)
                        .background(Primary, CircleShape)
                        .clickable {
                            if (voiceState is VoiceState.Listening || voiceState is VoiceState.Transcribing) {
                                voiceRecognizer.stopListening()
                            } else {
                                voiceRecognizer.startListening()
                            }
                        }
                        .testTag("voice_mic_toggle_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (voiceState is VoiceState.Listening || voiceState is VoiceState.Transcribing) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Listening",
                            tint = OnPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.MicOff,
                            contentDescription = "Tap to Listen",
                            tint = OnPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // State & Transcript feedback
            when (val state = voiceState) {
                is VoiceState.Listening -> {
                    Text(
                        text = "Listening... Speak your sale or question",
                        style = MaterialTheme.typography.titleMedium,
                        color = Primary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                    Text(
                        text = "e.g. \"Ramesh took 1kg onion, 2kg tomato, paid 50\"",
                        fontSize = 14.sp,
                        color = OnSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                is VoiceState.Transcribing -> {
                    Text(
                        text = "Hearing: \"${state.partialText}\"",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurface,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }

                is VoiceState.Success -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Understanding...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                is VoiceState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(width = 2.dp, color = BorderHeavy, shape = RoundedCornerShape(12.dp))
                            .background(DueRedContainer, RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = state.message,
                                fontSize = 14.sp,
                                color = DueRed,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .border(width = 1.dp, color = BorderHeavy, shape = CircleShape)
                                    .background(SurfaceLowest, CircleShape)
                                    .clickable { voiceRecognizer.startListening() }
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                                    .testTag("retry_voice_button")
                            ) {
                                Text("Tap to Retry", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                VoiceState.Idle -> {
                    Text(
                        text = "Tap the mic to start speaking",
                        style = MaterialTheme.typography.titleMedium,
                        color = OnSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Quick Voice Test / Simulation Chips
            Text(
                text = "OR TAP A SAMPLE COMMAND TO TEST:",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = OnSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            val sampleCommands = listOf(
                "Ramesh has taken 1kg onion, 2kg tomato and paid 100 now",
                "Today's product prices: 1kg onion is 50, 1kg tomato is 30, half litre milk is 40",
                "What is the remaining amount Ramesh has to pay?",
                "Ramesh paid 50",
                "Anita bought 5kg rice and 1 litre cooking oil, paid 200",
                "Who owes money?",
                "Today's sales"
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (cmd in sampleCommands) {
                    Box(
                        modifier = Modifier
                            .border(width = 1.dp, color = BorderHeavy, shape = RoundedCornerShape(14.dp))
                            .background(SurfaceLowest, RoundedCornerShape(14.dp))
                            .clickable { onSimulateCommand(cmd) }
                            .testTag("sample_voice_chip")
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (cmd.length > 36) cmd.take(33) + "..." else cmd,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = OnSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
