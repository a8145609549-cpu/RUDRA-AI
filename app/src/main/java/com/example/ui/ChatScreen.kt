package com.example.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.model.AppStrings
import com.example.ui.components.ChatComposerBar
import com.example.ui.components.ErrorBanner
import com.example.ui.components.MessageBubble
import com.example.ui.components.RudraTopBar
import com.example.ui.components.RudraWelcomeView
import com.example.ui.components.TypingIndicatorBubble
import com.example.ui.components.VoiceListeningBanner
import com.example.ui.voice.VoiceInputManager

@Composable
fun ChatScreen(
    viewModel: ChatViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = AppStrings.forLanguage(state.language)
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }

    val voiceManager = remember(context) {
        VoiceInputManager(context) { event ->
            viewModel.onVoiceEvent(event)
        }
    }

    DisposableEffect(voiceManager) {
        onDispose {
            voiceManager.stopAndDestroy()
        }
    }

    val startVoiceCapture: () -> Unit = {
        if (!voiceManager.isAvailable()) {
            viewModel.showNotice(strings.voiceUnavailable)
        } else {
            keyboardController?.hide()
            viewModel.onVoiceListeningStarted()
            voiceManager.startListening(state.language.speechLocale)
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startVoiceCapture()
        } else {
            viewModel.showNotice(strings.voicePermissionDenied)
        }
    }

    val handleMicClick: () -> Unit = {
        if (state.isListening) {
            voiceManager.stopListening()
            viewModel.onVoiceListeningStopped()
        } else {
            val hasPermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPermission) {
                startVoiceCapture()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    // Show transient notices cleanly via Snackbar
    LaunchedEffect(state.noticeMessage) {
        val msg = state.noticeMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeNotice()
        }
    }

    // Smoothly auto-scroll to newest content when messages or loading state changes
    val lastTextLength = state.messages.lastOrNull()?.text?.length ?: 0
    LaunchedEffect(state.messages.size, state.isLoadingFirstChunk, lastTextLength) {
        if (state.messages.isNotEmpty() || state.isLoadingFirstChunk) {
            val totalItems = state.messages.size + if (state.isLoadingFirstChunk) 1 else 0
            if (totalItems > 0) {
                listState.animateScrollToItem(index = totalItems - 1)
            }
        }
    }

    // Soft warm atmospheric glow behind the ivory paper canvas
    val glowPrimary = MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)
    val glowSecondary = MaterialTheme.colorScheme.secondary.copy(alpha = 0.05f)
    val bgColor = MaterialTheme.colorScheme.background

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(bgColor)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowPrimary, Color.Transparent),
                        center = Offset(size.width * 0.85f, size.height * 0.08f),
                        radius = size.width * 0.85f,
                    ),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowSecondary, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.88f),
                        radius = size.width * 0.75f,
                    ),
                )
            },
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.imePadding(),
            )
        },
        topBar = {
            RudraTopBar(
                language = state.language,
                strings = strings,
                hasMessages = state.messages.isNotEmpty(),
                onToggleLanguage = {
                    if (state.isListening) {
                        voiceManager.stopAndDestroy()
                        viewModel.onVoiceListeningStopped()
                    }
                    viewModel.toggleLanguage()
                },
                onNewChatClick = { viewModel.requestClearDialog(true) },
                modifier = Modifier.statusBarsPadding(),
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.widthIn(max = 680.dp)) {
                    Column {
                        AnimatedVisibility(
                            visible = state.errorMessage != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                        ) {
                            state.errorMessage?.let { error ->
                                ErrorBanner(
                                    message = error,
                                    strings = strings,
                                    canRetry = state.lastFailedPrompt != null,
                                    onRetry = { viewModel.retryLastFailedPrompt() },
                                    onDismiss = { viewModel.dismissError() },
                                )
                            }
                        }

                        VoiceListeningBanner(
                            isListening = state.isListening,
                            rmsDb = state.voiceRmsDb,
                            strings = strings,
                            onStopClick = {
                                voiceManager.stopListening()
                                viewModel.onVoiceListeningStopped()
                            },
                        )

                        ChatComposerBar(
                            inputText = state.inputText,
                            strings = strings,
                            isBusy = state.isBusy,
                            isListening = state.isListening,
                            onInputChange = { viewModel.updateInput(it) },
                            onSendClick = {
                                if (state.isListening) {
                                    voiceManager.stopListening()
                                }
                                keyboardController?.hide()
                                viewModel.sendMessage()
                            },
                            onStopClick = { viewModel.stopGeneration() },
                            onMicClick = handleMicClick,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
            ) {
                if (state.messages.isEmpty() && !state.isLoadingFirstChunk) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("welcome_list"),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        item {
                            RudraWelcomeView(
                                strings = strings,
                                onStarterClick = { prompt ->
                                    keyboardController?.hide()
                                    viewModel.sendMessage(prompt)
                                },
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("chat_message_list"),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                    ) {
                        items(
                            items = state.messages,
                            key = { it.id },
                        ) { message ->
                            MessageBubble(
                                message = message,
                                strings = strings,
                                onCopy = { textToCopy ->
                                    copyToClipboard(context, textToCopy)
                                    viewModel.showNotice(strings.copiedFeedback)
                                },
                            )
                        }

                        if (state.isLoadingFirstChunk) {
                            item(key = "typing_indicator") {
                                TypingIndicatorBubble(strings = strings)
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.showClearDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.requestClearDialog(false) },
            title = {
                Text(
                    text = strings.clearDialogTitle,
                    style = MaterialTheme.typography.headlineSmall,
                )
            },
            text = {
                Text(
                    text = strings.clearDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.clearChat() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.testTag("confirm_clear_chat_button"),
                ) {
                    Text(strings.clearConfirm)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { viewModel.requestClearDialog(false) },
                    modifier = Modifier.testTag("cancel_clear_chat_button"),
                ) {
                    Text(strings.cancel)
                }
            },
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val clip = ClipData.newPlainText("Rudra AI", text)
    clipboard?.setPrimaryClip(clip)
}
