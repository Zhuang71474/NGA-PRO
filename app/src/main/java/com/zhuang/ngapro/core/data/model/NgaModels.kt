package com.zhuang.ngapro.core.data.model

import androidx.compose.runtime.Immutable
import com.zhuang.ngapro.core.ubb.UbbBlock
import kotlinx.serialization.Serializable

@Serializable
data class BoardCategoryJson(
    val id: String = "",
    val name: String = "",
    val sub: List<BoardSubGroupJson> = emptyList()
)

@Serializable
data class BoardSubGroupJson(
    val name: String = "",
    val content: List<BoardItemJson> = emptyList()
)

@Serializable
data class BoardItemJson(
    val fid: Int = 0,
    val stid: Int = 0,
    val name: String = "",
    val nameS: String? = null,
    val info: String? = null,
    val infoS: String? = null,
    val infoL: String? = null,
    val icon: Int? = null
)

data class BoardInfo(
    val fid: Int,
    val stid: Int = 0,
    val name: String,
    val description: String = "",
    val iconId: Int = fid
) {
    val iconUrl: String
        get() = if (stid != 0) {
            "https://img4.nga.cn/proxy/cache_attach/ficon/${stid}v.png"
        } else {
            "https://img4.nga.cn/ngabbs/nga_classic/f/app/${iconId}.png"
        }

    val uniqueKey: String get() = "${fid}_${stid}"
}

data class SubBoardInfo(
    val fid: Int = 0,
    val stid: Int = 0,
    val name: String,
    val description: String = "",
    val subscribed: Boolean = true
)

@Immutable
data class TopicItem(
    val tid: Int,
    val fid: Int,
    val pid: Int = 0,
    val subject: String,
    val author: String,
    val authorId: Int = 0,
    val isAnonymous: Boolean = false,
    val replies: Int = 0,
    val postDate: Long = 0L,
    val lastPost: Long = 0L,
    val lastPoster: String = "",
    val boardName: String = "",
    val typeFlags: Int = 0,
    val titleFont: String = "",
    val recommend: Int = 0,
    val previewImages: List<String> = emptyList(),
    val replySnippet: String = ""
) {
    val isLocked: Boolean get() = (typeFlags and 1024) != 0
    val hasAttachment: Boolean get() = (typeFlags and 8192) != 0
    val isCollection: Boolean get() = (typeFlags and 32768) != 0
    val isPinned: Boolean get() = recommend > 9 || (typeFlags and 512) != 0 && recommend > 0

    val titleColorHex: Long?
        get() {
            // NGA titlefont encodes color bits in base64 or raw flags
            val lower = titleFont.lowercase()
            return when {
                lower.contains("red") || isPinned -> 0xFFC84333
                lower.contains("blue") -> 0xFF2F6FD6
                lower.contains("green") -> 0xFF2E8B57
                lower.contains("orange") -> 0xFFD97706
                else -> null
            }
        }
}

data class TopicListResult(
    val forumName: String = "",
    val fid: Int = 0,
    val totalRows: Int = 0,
    val page: Int = 1,
    val topics: List<TopicItem> = emptyList(),
    val subBoards: List<SubBoardInfo> = emptyList(),
    val serverTime: Long = 0L
)

data class AttachmentItem(
    val url: String,
    val thumbUrl: String,
    val name: String = "",
    val type: String = "img"
)

data class CommentItem(
    val pid: Int,
    val author: String,
    val authorId: Int,
    val avatarUrl: String,
    val content: String,
    val postDate: String
)

@Immutable
data class FloorItem(
    val pid: Int,
    val tid: Int,
    val fid: Int,
    val lou: Int,
    val author: String,
    val authorId: Int,
    val isAnonymous: Boolean = false,
    val avatarUrl: String = "",
    val memberGroup: String = "",
    val reputation: Float = 0f,
    val postCount: String = "",
    val regDate: String = "",
    val lastActiveDate: String = "",
    val ipLocation: String = "",
    val moneyText: String = "",
    val honor: String = "",
    val medals: List<String> = emptyList(),
    val isMuted: Boolean = false,
    val isNuked: Boolean = false,
    val subject: String = "",
    val content: String = "",
    val postDate: String = "",
    val postTimestamp: Long = 0L,
    val alterInfo: String = "",
    val signature: String = "",
    val score: Int = 0,
    val score2: Int = 0,
    val fromClient: String = "",
    val fromClientModel: String = "",
    val clientDeviceLabel: String = "",
    val attachments: List<AttachmentItem> = emptyList(),
    val comments: List<CommentItem> = emptyList(),
    val hotReplyPids: List<String> = emptyList(),
    val isBlocked: Boolean = false,
    val parsedBlocks: List<UbbBlock> = emptyList(),
    val allImages: List<String> = emptyList()
)

data class ThreadDetailResult(
    val tid: Int,
    val fid: Int,
    val subject: String,
    val authorId: Int,
    val author: String,
    val totalRows: Int,
    val rowsPerPage: Int = 20,
    val currentPage: Int = 1,
    val floors: List<FloorItem> = emptyList(),
    val hotFloors: List<FloorItem> = emptyList()
) {
    val totalPages: Int get() = ((totalRows - 1).coerceAtLeast(0) / rowsPerPage.coerceAtLeast(1)) + 1
}

data class NotificationItem(
    val type: Int,
    val fromUser: String,
    val fromUid: String,
    val subject: String,
    val tid: Int,
    val pid: Int,
    val timestamp: Long,
    val unread: Boolean
) {
    val typeLabel: String
        get() = when (type) {
            1 -> "回复了你的主题"
            2 -> "回复了你的评论"
            3 -> "贴条了你的主题"
            4 -> "贴条了你的回复"
            7, 8 -> "在帖子中 @ 了你"
            10, 11 -> "给你发了站内私信"
            else -> "互动通知"
        }
}

data class UserProfile(
    val uid: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val group: String = "",
    val fame: String = "0",
    val postCount: String = "0",
    val money: String = "0",
    val moneyText: String = "",
    val registerDate: String = "",
    val lastVisitDate: String = "",
    val ipLocation: String = "",
    val honor: String = "",
    val followCount: Int = 0,
    val followerCount: Int = 0,
    val signature: String = "",
    val isMuted: Boolean = false,
    val isNuked: Boolean = false
)

data class UploadAttachmentResult(
    val attachments: String,
    val attachmentsCheck: String,
    val url: String
)

data class VoteFloorResult(
    val message: String,
    val delta: Int
)

enum class ThemeMode(val label: String) {
    PARCHMENT("经典暖黄羊皮纸"),
    AMOLED_DARK("纯黑 AMOLED 护眼"),
    SYSTEM("跟随系统")
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.PARCHMENT,
    val domain: String = "https://bbs.nga.cn",
    val fontSizeSp: Int = 16,
    val showImages: Boolean = true,
    val showSignature: Boolean = false,
    val defaultStartCommunity: Boolean = true,
    val aiBaseUrl: String = "https://api.deepseek.com/v1",
    val aiApiKey: String = "",
    val aiModel: String = "deepseek-chat",
    val activeUid: String = "",
    val activeCid: String = "",
    val activeUsername: String = ""
) {
    val isLoggedIn: Boolean get() = activeUid.isNotBlank() && activeCid.isNotBlank()
    val cookieHeader: String
        get() = if (isLoggedIn) "ngaPassportUid=$activeUid; ngaPassportCid=$activeCid" else ""
}
