package com.linkup.app.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class AuthUser(
    val id: String,
    val email: String? = null
)

@Serializable
data class AuthSession(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("expires_at") val expiresAt: Long = 0L,
    @SerialName("expires_in") val expiresIn: Long = 3600L,
    val user: AuthUser
)

@Serializable
data class UserProfile(
    val id: String,
    @SerialName("full_name") val fullName: String? = null,
    val username: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val level: String? = null,
    @SerialName("linkoin_balance") val linkoinBalance: Int = 0,
    @SerialName("current_streak") val currentStreak: Int = 0,
    @SerialName("longest_streak") val longestStreak: Int = 0,
    @SerialName("university_id") val universityId: String? = null,
    val department: String? = null,
    @SerialName("freshman_stream") val freshmanStream: String? = null,
    @SerialName("target_department") val targetDepartment: String? = null,
    val program: String? = null,
    val year: String? = null,
    val phone: String? = null,
    val bio: String? = null,
    val theme: String? = null,
    val sex: String? = null,
    @SerialName("class_id") val classId: String? = null,
    @SerialName("is_pro") val isPro: Boolean = false,
    @SerialName("pro_expires_at") val proExpiresAt: String? = null,
    @SerialName("registered_with_telegram") val registeredWithTelegram: Boolean = false,
    @SerialName("telegram_id") val telegramId: Long? = null,
    @SerialName("telegram_username") val telegramUsername: String? = null,
    @SerialName("show_on_leaderboard") val showOnLeaderboard: Boolean = true
)


@Serializable
data class ExtractedDeadline(
    val id: String,
    @SerialName("channel_id") val channelId: String? = null,
    val title: String = "",
    val description: String? = null,
    @SerialName("event_type") val eventType: String? = null,
    @SerialName("event_date") val eventDate: String? = null,
    @SerialName("channel_name") val channelName: String? = null
)

@Serializable
data class LiveStudySession(
    val id: String,
    @SerialName("conversation_id") val conversationId: String,
    @SerialName("course_name") val courseName: String? = null,
    @SerialName("lesson_topic") val lessonTopic: String? = null,
    @SerialName("dynamic_message") val dynamicMessage: String? = null,
    @SerialName("participant_count") val participantCount: Int = 0
)

@Serializable
data class ConversationSummary(
    @SerialName("conversation_id") val conversationId: String,
    val type: String = "dm",
    val title: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("other_user_id") val otherUserId: String? = null,
    @SerialName("other_user_name") val otherUserName: String? = null,
    @SerialName("other_user_avatar") val otherUserAvatar: String? = null,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
    @SerialName("last_message_text") val lastMessageText: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("unread_count") val unreadCount: Int = 0,
    val metadata: kotlinx.serialization.json.JsonObject? = null
)

@Serializable
data class SuggestedSquadItem(
    @SerialName("conversation_id") val conversationId: String,
    val title: String = "",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("member_count") val memberCount: Int = 0,
    @SerialName("owner_name") val ownerName: String? = null,
    @SerialName("relevance_score") val relevanceScore: Int = 0,
    @SerialName("is_member") val isMember: Boolean = false,
    val metadata: kotlinx.serialization.json.JsonObject? = null
)

@Serializable
data class DiscoveryPeerItem(
    val id: String,
    @SerialName("full_name") val fullName: String? = null,
    val username: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val tier: Int = 3
)

@Serializable
data class GlobalSearchItem(
    val id: String,
    val type: String = "user",
    val title: String = "",
    val subtitle: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("is_member") val isMember: Boolean = false,
    val metadata: kotlinx.serialization.json.JsonObject? = null
)

@Serializable
data class PollData(
    val question: String = "",
    val description: String? = null,
    val options: List<String> = emptyList(),
    @SerialName("quiz_mode") val quizMode: Boolean = false,
    @SerialName("correct_option_index") val correctOptionIndex: Int? = null,
    @SerialName("multiple_answers") val multipleAnswers: Boolean = false,
    @SerialName("allow_revote") val allowRevote: Boolean = true,
    val deadline: String? = null,
    @SerialName("is_stopped") val isStopped: Boolean = false
)

@Serializable
data class PollVoteItem(
    @SerialName("user_id") val userId: String = "",
    @SerialName("option_index") val optionIndex: Int = 0
)

@Serializable
data class NoteAttachment(
    val name: String? = null,
    val url: String? = null,
    val path: String? = null,
    val type: String? = null,
    val size: Long = 0L,
    @SerialName("book_id") val bookId: String? = null,
    @SerialName("book_title") val bookTitle: String? = null,
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("page_number") val pageNumber: Int = 1,
    val text: String? = null,
    @SerialName("poll_data") val pollData: PollData? = null
)

@Serializable
data class NoteForwardMeta(
    @SerialName("original_sender_id") val originalSenderId: String? = null,
    @SerialName("original_sender_name") val originalSenderName: String? = null,
    @SerialName("original_sender_avatar") val originalSenderAvatar: String? = null,
    @SerialName("original_conversation_id") val originalConversationId: String? = null,
    @SerialName("original_conversation_title") val originalConversationTitle: String? = null
)

@Serializable
data class ChatMessageItem(
    val id: String = "",
    @SerialName("conversation_id") val conversationId: String = "",
    @SerialName("sender_id") val senderId: String? = null,
    val text: String? = null,
    @SerialName("reply_to_id") val replyToId: String? = null,
    @SerialName("is_edited") val isEdited: Boolean = false,
    val attachments: List<NoteAttachment> = emptyList(),
    @SerialName("forward_meta") val forwardMeta: NoteForwardMeta? = null,
    @SerialName("created_at") val createdAt: String? = null,
    val status: String = "sent"
)

@Serializable
data class PublicProfileInfo(
    val id: String = "",
    @SerialName("full_name") val fullName: String? = null,
    val username: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val department: String? = null,
    val level: String? = null,
    val bio: String? = null,
    @SerialName("is_pro") val isPro: Boolean = false
)

@Serializable
data class ConversationMemberRaw(
    @SerialName("user_id") val userId: String = "",
    val role: String? = "member",
    @SerialName("muted_until") val mutedUntil: String? = null
)

@Serializable
data class GroupConversationRow(
    val id: String = "",
    val title: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    val metadata: kotlinx.serialization.json.JsonObject? = null
)

data class ChatMemberUi(
    val userId: String,
    val role: String?,
    val isCurrentMember: Boolean,
    val name: String,
    val avatar: String,
    val isPro: Boolean = false,
    val mutedUntil: String? = null
)

data class ActiveChatTarget(
    val key: String,
    val conversationId: String? = null,
    val type: String = "dm",
    val title: String = "",
    val avatarUrl: String? = null,
    val otherUserId: String? = null,
    val otherUserLastSeen: String? = null,
    val metadata: kotlinx.serialization.json.JsonObject? = null,
    val isPreview: Boolean = false,
    val targetMessageId: String? = null
)

data class ForwardPayload(
    val text: String? = null,
    val attachments: List<NoteAttachment> = emptyList(),
    val forwardMeta: NoteForwardMeta? = null,
    val sourceTitle: String = "My Notes",
    val isQuote: Boolean = false,
    val quoteAttachment: NoteAttachment? = null
)

@Serializable
data class DeviceSyncResult(
    val status: String = "",
    @SerialName("current_primary_name") val currentPrimaryName: String? = null
)

@Serializable
data class HeartbeatResult(
    val status: String = "ok",
    @SerialName("holder_name") val holderName: String? = null
)

enum class AppTab(val id: String) {
    HOME("home"),
    DISCOVER("discover"),
    STUDY("study"),
    CONNECT("connect"),
    PROFILE("profile")
}
@Serializable
data class BookItem(
    val id: String,
    val title: String = "",
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    val icon: String? = null,
    @SerialName("friendly_name") val friendlyName: String? = null,
    val category: String? = null,
    @SerialName("is_published") val isPublished: Boolean = true,
    val isExamTrigger: Boolean = false,
    val isFlashcardTrigger: Boolean = false
)

@Serializable
data class UniversityItem(
    val id: String,
    val name: String = "",
    @SerialName("short_name") val shortName: String? = null,
    val icon: String? = null
)

@Serializable
data class BookListResponse(
    val books: List<BookItem> = emptyList()
)

@Serializable
data class UniversityListResponse(
    val universities: List<UniversityItem> = emptyList()
)

@Serializable
data class LastReadBook(
    val id: String,
    val title: String,
    @SerialName("course_code") val courseCode: String? = null,
    val page: Int = 1,
    @SerialName("cover_url") val coverUrl: String? = null
)

@Serializable
data class CourseDeckSummary(
    @SerialName("course_code") val courseCode: String = "",
    val title: String = "",
    @SerialName("total_cards") val totalCards: Int = 0,
    @SerialName("due_cards") val dueCards: Int = 0
)

@Serializable
data class FlashcardDeckStats(
    @SerialName("mistakes_due") val mistakesDue: Int = 0,
    @SerialName("course_decks") val courseDecks: List<CourseDeckSummary> = emptyList()
)

@Serializable
data class FlashcardChapterItem(
    val title: String = "",
    @SerialName("is_pro_gated") val isProGated: Boolean = false
)

@Serializable
data class SrsFlashcard(
    val id: String = "",
    val front: String = "",
    val back: String = "",
    val ref: String? = null,
    @SerialName("chapter_title") val chapterTitle: String? = null,
    @SerialName("is_mistake") val isMistake: Boolean = false,
    @SerialName("due_status") val dueStatus: String? = null
)
@Serializable
data class BookPage(
    val id: String = "",
    @SerialName("page_number") val pageNumber: Int = 1,
    @SerialName("page_key") val pageKey: String = "",
    @SerialName("manual_flag") val manualFlag: String? = null,
    @SerialName("content_json") val contentJson: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("is_cover") val isCover: Boolean = false
)

@Serializable
data class TocNode(
    val title: String = "",
    val page: Int? = null,
    val children: List<TocNode> = emptyList()
)

@Serializable
data class BookReaderPayload(
    @SerialName("book_id") val bookId: String = "",
    val title: String = "",
    @SerialName("course_code") val courseCode: String? = null,
    val prefix: String? = null,
    @SerialName("page_offset") val pageOffset: Int = 0,
    @SerialName("custom_css") val customCss: String? = null,
    @SerialName("ai_explore_enabled") val aiExploreEnabled: Boolean = false,
    val toc: List<TocNode> = emptyList(),
    val pages: List<BookPage> = emptyList(),
    val error: String? = null
)

@Serializable
data class ExamMeta(
    val id: String? = null,
    @SerialName("university_name") val universityName: String? = null,
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("exam_type") val examType: String? = null,
    val date: String? = null
)

@Serializable
data class MappedQuestion(
    val id: String = "",
    @SerialName("page_key") val pageKey: String = "",
    @SerialName("content_index") val contentIndex: Int = 0,
    val text: String = "",
    @SerialName("question_type") val questionType: String? = null,
    val options: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("correct_answer") val correctAnswer: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("matching_data") val matchingData: kotlinx.serialization.json.JsonElement? = null,
    val explanation: String? = null,
    @SerialName("topic_tag") val topicTag: String? = null,
    @SerialName("exam_meta") val examMeta: ExamMeta? = null
)

@Serializable
data class MappedQuestionsResponse(
    val questions: List<MappedQuestion> = emptyList()
)

@Serializable
data class VisualSheet(
    val id: String = "",
    @SerialName("topic_title") val topicTitle: String? = null,
    @SerialName("html_body") val htmlBody: String? = null,
    @SerialName("scoped_css") val scopedCss: String? = null,
    @SerialName("page_number") val pageNumber: Int = 1,
    @SerialName("chapter_number") val chapterNumber: Int = 1
)

@Serializable
data class NoteRequestStatus(
    val count: Int = 0,
    @SerialName("has_voted") val hasVoted: Boolean = false
)

data class MiniMironContext(
    val selectedText: String,
    val bookTitle: String,
    val courseCode: String,
    val pageNumber: Int,
    val sectionInfo: String,
    val surroundingText: String,
    val fullPrompt: String
)

data class MiniMironMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String
)
@Serializable
data class ExamCourseRef(
    val code: String? = null,
    val name: String? = null,
    val icon: String? = null
)

@Serializable
data class ExamUniRef(
    val name: String? = null
)

@Serializable
data class ExamItem(
    val id: String = "",
    @SerialName("exam_type") val examType: String? = null,
    val type: String? = null,
    val date: String? = null,
    @SerialName("time_allowed_minutes") val timeAllowedMinutes: Int? = null,
    @SerialName("total_marks") val totalMarks: Double? = null,
    @SerialName("university_id") val universityId: String? = null,
    @SerialName("course_id") val courseId: String? = null,
    @SerialName("course_name") val courseName: String? = null,
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("university_name") val universityName: String? = null,
    val icon: String? = null,
    @SerialName("is_pro_gated") val isProGated: Boolean = false,
    val courses: ExamCourseRef? = null,
    val universities: ExamUniRef? = null
)

@Serializable
data class ExamListResponse(
    val exams: List<ExamItem> = emptyList()
)

@Serializable
data class ExamQuestion(
    val id: String = "",
    val text: String = "",
    @SerialName("question_type") val questionType: String? = null,
    val options: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("correct_answer") val correctAnswer: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("matching_data") val matchingData: kotlinx.serialization.json.JsonElement? = null,
    val explanation: String? = null,
    @SerialName("topic_tag") val topicTag: String? = null,
    val points: Double? = null
)

@Serializable
data class ExamSection(
    val id: String = "",
    val title: String = "",
    val instructions: String = "",
    val questions: List<ExamQuestion> = emptyList()
)

@Serializable
data class ExamQuestionsResponse(
    @SerialName("course_name") val courseName: String? = null,
    @SerialName("course_code") val courseCode: String? = null,
    val sections: List<ExamSection> = emptyList()
)

@Serializable
data class QuestionHintResponse(
    val found: Boolean = false,
    @SerialName("book_id") val bookId: String? = null,
    @SerialName("book_title") val bookTitle: String? = null,
    @SerialName("page_number") val pageNumber: Int? = null,
    @SerialName("content_index") val contentIndex: Int = 0,
    val snippet: String? = null
)
@Serializable
data class ProfileNextAction(
    val type: String = "",
    val target: String? = null,
    val icon: String? = null,
    val label: String = "",
    val badge: String = ""
)

@Serializable
data class ProfileCompletionStatus(
    val score: Int = 0,
    @SerialName("next_action") val nextAction: ProfileNextAction? = null
)

@Serializable
data class ObservatorySummary(
    @SerialName("mastery_rating") val masteryRating: Int? = null
)

@Serializable
data class PaymentMethodDetails(
    @SerialName("bank_name") val bankName: String? = null,
    @SerialName("account_name") val accountName: String? = null,
    @SerialName("account_number") val accountNumber: String? = null,
    @SerialName("phone_number") val phoneNumber: String? = null,
    @SerialName("icon_url") val iconUrl: String? = null
)

@Serializable
data class PaymentMethodsResponse(
    val cbe: PaymentMethodDetails? = null,
    val telebirr: PaymentMethodDetails? = null
)

@Serializable
data class MembershipPlanQuote(
    val title: String? = null,
    val period: String? = null,
    @SerialName("final_price") val finalPrice: Double? = null,
    @SerialName("savings_pct") val savingsPct: Double? = null
)

@Serializable
data class MembershipPlansMap(
    val semester: MembershipPlanQuote? = null,
    val annual: MembershipPlanQuote? = null
)

@Serializable
data class MembershipQuoteResponse(
    val plans: MembershipPlansMap? = null
)

@Serializable
data class PaymentSubmissionItem(
    val id: String? = null,
    val plan: String = "annual",
    val amount: Double = 0.0,
    @SerialName("payment_method") val paymentMethod: String = "cbe",
    @SerialName("transaction_ref") val transactionRef: String? = null,
    @SerialName("sms_text") val smsText: String? = null,
    @SerialName("screenshot_url") val screenshotUrl: String? = null,
    val status: String = "pending",
    @SerialName("rejection_reason") val rejectionReason: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)
@Serializable
data class ObservatoryPlayer(
    val id: String = "",
    val rank: Int = 0,
    val name: String = "Scholar",
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("mastery_rating") val masteryRating: Int = 0,
    @SerialName("is_user") val isUser: Boolean = false,
    @SerialName("is_pro") val isPro: Boolean = false
)

@Serializable
data class ObservatoryStanding(
    val rank: Int? = null,
    @SerialName("total_scholars") val totalScholars: Int? = null,
    val name: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
    @SerialName("mastery_rating") val masteryRating: Int = 0,
    @SerialName("is_top10") val isTop10: Boolean = false,
    @SerialName("is_hidden") val isHidden: Boolean = false,
    @SerialName("is_pro") val isPro: Boolean = false
)

@Serializable
data class ObservatoryWeeklyBar(
    val day: String = "",
    val hours: Double = 0.0,
    @SerialName("active_seconds") val activeSeconds: Int = 0,
    @SerialName("is_today") val isToday: Boolean = false
)

@Serializable
data class ObservatoryData(
    @SerialName("mastery_rating") val masteryRating: Int = 0,
    @SerialName("current_streak") val currentStreak: Int = 0,
    val leaderboard: List<ObservatoryPlayer> = emptyList(),
    @SerialName("my_standing") val myStanding: ObservatoryStanding? = null,
    @SerialName("weekly_velocity") val weeklyVelocity: List<ObservatoryWeeklyBar> = emptyList()
)

@Serializable
data class TargetTgGroup(
    val id: String = "",
    val title: String? = null,
    val handle: String = "",
    val url: String? = null,
    val reward: Int = 30
)

@Serializable
data class ReferralItem(
    val id: String = "",
    @SerialName("referee_name") val refereeName: String = "Scholar",
    @SerialName("referee_username") val refereeUsername: String = "",
    @SerialName("referee_avatar") val refereeAvatar: String? = null,
    val status: String = "pending",
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class ReferralMilestoneItem(
    val tier: Int = 0,
    @SerialName("duration_label") val durationLabel: String = "",
    @SerialName("is_unlocked") val isUnlocked: Boolean = false,
    @SerialName("is_claimed") val isClaimed: Boolean = false
)

@Serializable
data class ReferralMilestonesResponse(
    @SerialName("completed_count") val completedCount: Int = 0,
    val milestones: List<ReferralMilestoneItem> = emptyList()
)

@Serializable
data class StreakMissionData(
    val target: Int = 7,
    val current: Int = 0,
    val reward: Int = 0,
    val status: String = "in_progress"
)
@Serializable
data class MironThread(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val title: String = "New Conversation",
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("context_passage") val contextPassage: String? = null,
    @SerialName("is_pinned") val isPinned: Boolean = false,
    @SerialName("last_message_at") val lastMessageAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class MironMessageRow(
    val id: String = "",
    @SerialName("thread_id") val threadId: String = "",
    @SerialName("user_id") val userId: String? = null,
    val role: String = "miron",
    val text: String = "",
    @SerialName("thought_process") val thoughtProcess: String? = null,
    val snapshots: kotlinx.serialization.json.JsonElement? = null,
    val quizzes: kotlinx.serialization.json.JsonElement? = null,
    val flashcards: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("ui_command") val uiCommand: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("created_at") val createdAt: String? = null
)

data class MironHistoryItem(
    val side: String,
    val text: String
)

data class MironLaunchPayload(
    val key: Long = System.currentTimeMillis(),
    val text: String? = null,
    val autoSend: Boolean = false,
    val preloadedHistory: List<MironHistoryItem>? = null,
    val title: String? = null,
    val courseCode: String? = null
)
@Serializable
data class AudioLessonStub(
    val id: String = "",
    @SerialName("book_id") val bookId: String = "",
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("chapter_title") val chapterTitle: String? = null,
    @SerialName("section_title") val sectionTitle: String? = null,
    @SerialName("page_number") val pageNumber: Int? = null,
    @SerialName("duration_seconds") val durationSeconds: Double? = null,
    @SerialName("sections_manifest") val sectionsManifest: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("created_at") val createdAt: String? = null
)

@Serializable
data class AudioLessonFull(
    val id: String = "",
    @SerialName("book_id") val bookId: String? = null,
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("chapter_title") val chapterTitle: String? = null,
    @SerialName("section_title") val sectionTitle: String? = null,
    @SerialName("page_number") val pageNumber: Int? = null,
    @SerialName("duration_seconds") val durationSeconds: Double? = null,
    @SerialName("audio_url") val audioUrl: String? = null,
    @SerialName("cue_timeline") val cueTimeline: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("word_timestamps") val wordTimestamps: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("sections_manifest") val sectionsManifest: kotlinx.serialization.json.JsonElement? = null,
    @SerialName("script_raw") val scriptRaw: String? = null
)

@Serializable
data class CourseVisualAsset(
    val id: String = "",
    @SerialName("asset_type") val assetType: String? = null,
    val title: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    @SerialName("content_payload") val contentPayload: String? = null,
    val metadata: kotlinx.serialization.json.JsonElement? = null
)

@Serializable
data class BookPageBlockRow(
    @SerialName("book_id") val bookId: String? = null,
    @SerialName("book_title") val bookTitle: String? = null,
    @SerialName("course_code") val courseCode: String? = null,
    @SerialName("page_number") val pageNumber: Int = 1,
    @SerialName("content_json") val contentJson: kotlinx.serialization.json.JsonElement? = null
)

@Serializable
data class MironLectureProgress(
    val bookId: String = "",
    val bookTitle: String = "",
    val courseCode: String = "",
    val chapterTitle: String = "",
    val lessonId: String = "",
    val sectionTitle: String = "",
    val sectionTag: String = "",
    val currentTime: Int = 0,
    val duration: Int = 0,
    val updatedAt: Long = 0L,
    val completedLessonIds: List<String> = emptyList()
)