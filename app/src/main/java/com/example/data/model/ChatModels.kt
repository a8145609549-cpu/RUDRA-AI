package com.example.data.model

enum class AppLanguage(
    val code: String,
    val label: String,
    val speechLocale: String,
    val toggleTargetLabel: String,
) {
    BENGALI(
        code = "bn",
        label = "বাংলা",
        speechLocale = "bn-BD",
        toggleTargetLabel = "EN",
    ),
    ENGLISH(
        code = "en",
        label = "EN",
        speechLocale = "en-US",
        toggleTargetLabel = "বাংলা",
    ),
}

enum class MessageRole {
    USER,
    ASSISTANT,
}

data class ChatMessage(
    val id: Long = 0L,
    val role: MessageRole,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis(),
    val isStreaming: Boolean = false,
)

data class StarterPrompt(
    val title: String,
    val prompt: String,
    val iconName: String,
)

data class LocalizedStrings(
    val appName: String,
    val subtitle: String,
    val welcomeGreeting: String,
    val welcomeDescription: String,
    val inputPlaceholder: String,
    val listeningHint: String,
    val listeningSubtitle: String,
    val thinkingStatus: String,
    val newChatTooltip: String,
    val clearDialogTitle: String,
    val clearDialogBody: String,
    val clearConfirm: String,
    val cancel: String,
    val copyAction: String,
    val copiedFeedback: String,
    val retryAction: String,
    val errorTimeout: String,
    val errorEmptyResponse: String,
    val errorGenericPrefix: String,
    val voicePermissionDenied: String,
    val voiceUnavailable: String,
    val voiceNoSpeech: String,
    val voiceErrorGeneric: String,
    val voiceTapToStop: String,
    val startersHeader: String,
    val starters: List<StarterPrompt>,
)

object AppStrings {
    val bengali = LocalizedStrings(
        appName = "Rudra AI",
        subtitle = "আপনার সহজ বাংলা সহায়ক",
        welcomeGreeting = "নমস্কার! আমি রুদ্র AI",
        welcomeDescription = "যেকোনো প্রশ্ন লিখুন বা মুখে বলুন — বাংলা ও ইংরেজিতে সহজ উত্তর পাবেন।",
        inputPlaceholder = "এখানে আপনার প্রশ্ন লিখুন...",
        listeningHint = "শুনছি... এখন বলুন",
        listeningSubtitle = "থামাতে মাইক বাটনে ট্যাপ করুন",
        thinkingStatus = "রুদ্র ভাবছে...",
        newChatTooltip = "নতুন চ্যাট",
        clearDialogTitle = "নতুন চ্যাট শুরু করবেন?",
        clearDialogBody = "বর্তমান কথোপকথন মুছে যাবে এবং একটি নতুন চ্যাট শুরু হবে।",
        clearConfirm = "মুছে ফেলুন",
        cancel = "বাতিল",
        copyAction = "কপি",
        copiedFeedback = "কপি করা হয়েছে",
        retryAction = "আবার চেষ্টা করুন",
        errorTimeout = "উত্তর আসতে বেশি সময় লাগছে। অনুগ্রহ করে আবার চেষ্টা করুন।",
        errorEmptyResponse = "কোনো উত্তর পাওয়া যায়নি। অনুগ্রহ করে আবার চেষ্টা করুন।",
        errorGenericPrefix = "সমস্যা হয়েছে: ",
        voicePermissionDenied = "ভয়েস ইনপুটের জন্য মাইক্রোফোন অনুমতি দিন।",
        voiceUnavailable = "এই ডিভাইসে ভয়েস টাইপিং সাপোর্ট করছে না।",
        voiceNoSpeech = "কোনো কথা শোনা যায়নি। আবার চেষ্টা করুন।",
        voiceErrorGeneric = "ভয়েস ইনপুটে সমস্যা হয়েছে। আবার চেষ্টা করুন।",
        voiceTapToStop = "থামুন",
        startersHeader = "শুরু করতে বেছে নিন",
        starters = listOf(
            StarterPrompt(
                title = "একটি সহজ চিঠি লিখুন",
                prompt = "অফিসের ছুটির জন্য একটি সহজ ও ভদ্র চিঠি বাংলায় লিখে দাও।",
                iconName = "edit",
            ),
            StarterPrompt(
                title = "দ্রুত রান্নার রেসিপি",
                prompt = "ঘরে থাকা সাধারণ উপকরণে ২০ মিনিটে তৈরি করা যায় এমন একটি স্বাস্থ্যকর নাস্তার রেসিপি দাও।",
                iconName = "recipe",
            ),
            StarterPrompt(
                title = "ইংরেজি থেকে বাংলা অনুবাদ",
                prompt = "\"Consistency is the key to learning any new skill.\" — এই বাক্যটি সহজ বাংলায় অনুবাদ ও ব্যাখ্যা করো।",
                iconName = "translate",
            ),
            StarterPrompt(
                title = "সহজ ভাষায় AI বোঝাও",
                prompt = "একজন সাধারণ মানুষের বোঝার মতো করে খুব সহজ বাংলায় আর্টিফিশিয়াল ইন্টেলিজেন্স (AI) কী বোঝাও।",
                iconName = "bulb",
            ),
        ),
    )

    val english = LocalizedStrings(
        appName = "Rudra AI",
        subtitle = "Your simple bilingual assistant",
        welcomeGreeting = "Hello! I'm Rudra AI",
        welcomeDescription = "Type or speak your question in English or Bengali for clear, helpful answers.",
        inputPlaceholder = "Ask Rudra anything...",
        listeningHint = "Listening... speak now",
        listeningSubtitle = "Tap the mic button to stop",
        thinkingStatus = "Rudra is thinking...",
        newChatTooltip = "New chat",
        clearDialogTitle = "Start a new chat?",
        clearDialogBody = "This will clear your current conversation and begin a fresh chat.",
        clearConfirm = "Clear chat",
        cancel = "Cancel",
        copyAction = "Copy",
        copiedFeedback = "Copied to clipboard",
        retryAction = "Retry",
        errorTimeout = "Response timed out. Please try again.",
        errorEmptyResponse = "No response received. Please try again.",
        errorGenericPrefix = "Something went wrong: ",
        voicePermissionDenied = "Please allow microphone permission to use voice input.",
        voiceUnavailable = "Voice recognition is not available on this device.",
        voiceNoSpeech = "No speech detected. Please try again.",
        voiceErrorGeneric = "Voice input encountered an error. Please try again.",
        voiceTapToStop = "Stop",
        startersHeader = "Try asking",
        starters = listOf(
            StarterPrompt(
                title = "Write a polite email",
                prompt = "Write a short, polite email requesting one day of leave tomorrow.",
                iconName = "edit",
            ),
            StarterPrompt(
                title = "Quick healthy recipe",
                prompt = "Suggest a simple healthy breakfast I can make in 15 minutes with common ingredients.",
                iconName = "recipe",
            ),
            StarterPrompt(
                title = "Translate to Bengali",
                prompt = "Translate \"Have a wonderful and peaceful day ahead!\" into natural Bengali.",
                iconName = "translate",
            ),
            StarterPrompt(
                title = "Explain AI simply",
                prompt = "Explain how artificial intelligence works in simple everyday words.",
                iconName = "bulb",
            ),
        ),
    )

    fun forLanguage(language: AppLanguage): LocalizedStrings = when (language) {
        AppLanguage.BENGALI -> bengali
        AppLanguage.ENGLISH -> english
    }
}
