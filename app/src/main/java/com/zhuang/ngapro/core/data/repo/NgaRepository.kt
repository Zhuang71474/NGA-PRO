package com.zhuang.ngapro.core.data.repo

import android.content.Context
import com.zhuang.ngapro.core.data.db.BlockedKeywordEntity
import com.zhuang.ngapro.core.data.db.BlockedUserEntity
import com.zhuang.ngapro.core.data.db.FavoriteBoardEntity
import com.zhuang.ngapro.core.data.db.NgaDao
import com.zhuang.ngapro.core.data.db.ReadHistoryEntity
import com.zhuang.ngapro.core.data.db.RecentBoardEntity
import com.zhuang.ngapro.core.data.db.SavedAccountEntity
import com.zhuang.ngapro.core.data.model.AppSettings
import com.zhuang.ngapro.core.data.model.BoardCategoryJson
import com.zhuang.ngapro.core.data.model.BoardInfo
import com.zhuang.ngapro.core.data.model.NotificationItem
import com.zhuang.ngapro.core.data.model.ThreadDetailResult
import com.zhuang.ngapro.core.data.model.TopicListResult
import com.zhuang.ngapro.core.data.model.UploadAttachmentResult
import com.zhuang.ngapro.core.data.model.UserProfile
import com.zhuang.ngapro.core.data.model.VoteFloorResult
import com.zhuang.ngapro.core.data.prefs.SettingsRepository
import com.zhuang.ngapro.core.network.AiSummaryClient
import com.zhuang.ngapro.core.network.NgaApiService
import com.zhuang.ngapro.core.ubb.UbbParser
import com.zhuang.ngapro.nativeui.UbbSpannableRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

class NgaRepository(
    private val context: Context,
    private val api: NgaApiService,
    private val dao: NgaDao,
    val settingsRepo: SettingsRepository,
    private val aiClient: AiSummaryClient
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private var cachedCategories: List<BoardCategoryJson>? = null
    private val topicCache = ConcurrentHashMap<String, TopicListResult>()
    private val threadCache = ConcurrentHashMap<String, ThreadDetailResult>()
    private val uidIpCache = ConcurrentHashMap<Int, String>()

    fun getCachedTopicList(key: String): TopicListResult? = topicCache[key]
    fun getCachedThreadDetail(tid: Int, page: Int, authorId: Int): ThreadDetailResult? =
        threadCache["${tid}_${page}_$authorId"]
    fun getCachedUserIp(uid: Int): String? = uidIpCache[uid]

    val settingsFlow: Flow<AppSettings> = settingsRepo.settingsFlow

    val favoriteBoardsFlow: Flow<List<BoardInfo>> = dao.observeFavoriteBoards().map { list ->
        list.map { BoardInfo(it.fid, it.stid, it.name, it.description, it.iconId) }
    }

    val recentBoardsFlow: Flow<List<BoardInfo>> = dao.observeRecentBoards().map { list ->
        list.map { BoardInfo(it.fid, it.stid, it.name, it.description, it.iconId) }
    }

    val readHistoryFlow: Flow<List<ReadHistoryEntity>> = dao.observeReadHistory()
    val blockedKeywordsFlow: Flow<List<BlockedKeywordEntity>> = dao.observeBlockedKeywords()
    val blockedUsersFlow: Flow<List<BlockedUserEntity>> = dao.observeBlockedUsers()
    val savedAccountsFlow: Flow<List<SavedAccountEntity>> = dao.observeSavedAccounts()

    suspend fun ensureDefaultFavoriteBoards() {
        if (dao.favoriteBoardCount() > 0) return
        val defaults = listOf(
            BoardInfo(fid = -7, name = "网事杂谈", description = "大漩涡水区"),
            BoardInfo(fid = 516, name = "王者荣耀", description = "王者荣耀讨论区"),
            BoardInfo(fid = 321, name = "DOTA2", description = "DOTA2 讨论区"),
            BoardInfo(fid = -7861121, name = "晴风村", description = "情感交流"),
            BoardInfo(fid = 436, name = "消费电子IT新闻", description = "数码硬件资讯"),
            BoardInfo(fid = 334, name = "硬件配置", description = "PC 装机硬件"),
            BoardInfo(fid = 7, name = "艾泽拉斯议事厅", description = "魔兽主讨论区"),
            BoardInfo(fid = 414, name = "游戏综合讨论", description = "单机主机综合")
        )
        dao.insertFavoriteBoards(
            defaults.mapIndexed { idx, b ->
                FavoriteBoardEntity(
                    uniqueKey = b.uniqueKey,
                    fid = b.fid,
                    stid = b.stid,
                    name = b.name,
                    description = b.description,
                    iconId = b.iconId,
                    sortOrder = idx
                )
            }
        )
    }

    private var cachedLiveCategories: List<BoardCategoryJson>? = null

    suspend fun loadBoardCategories(): List<BoardCategoryJson> = withContext(Dispatchers.IO) {
        cachedLiveCategories?.let { return@withContext it }
        cachedCategories?.let { return@withContext it }
        val text = context.assets.open("json/category.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val parsed = json.decodeFromString<List<BoardCategoryJson>>(text)
        cachedCategories = parsed
        parsed
    }

    suspend fun refreshOfficialCategories(): List<BoardCategoryJson>? = withContext(Dispatchers.IO) {
        cachedLiveCategories?.let { return@withContext it }
        val live = api.fetchOfficialCategories().getOrNull()?.takeIf { it.isNotEmpty() }
        if (live != null) {
            cachedLiveCategories = live
        }
        live
    }

    suspend fun syncCloudFavoriteBoards(): Result<Int> = withContext(Dispatchers.IO) {
        val settings = settingsRepo.settingsFlow.first()
        if (!settings.isLoggedIn) return@withContext Result.failure(IllegalStateException("请先登录 NGA 账号"))
        api.fetchCloudFavoriteBoards().map { cloudBoards ->
            if (cloudBoards.isNotEmpty()) {
                val baseOrder = dao.favoriteBoardCount()
                cloudBoards.forEachIndexed { idx, b ->
                    dao.upsertFavoriteBoard(
                        FavoriteBoardEntity(
                            uniqueKey = b.uniqueKey,
                            fid = b.fid,
                            stid = b.stid,
                            name = b.name,
                            description = b.description,
                            iconId = b.iconId,
                            sortOrder = idx
                        )
                    )
                }
                baseOrder // unused; return synced count below
            }
            cloudBoards.size
        }
    }

    suspend fun searchLocalBoards(query: String): List<BoardInfo> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val cats = loadBoardCategories()
        val matches = mutableListOf<BoardInfo>()
        val seen = mutableSetOf<String>()
        for (cat in cats) {
            for (sub in cat.sub) {
                for (b in sub.content) {
                    val info = BoardInfo(
                        fid = b.fid,
                        stid = b.stid,
                        name = b.name,
                        description = b.info ?: b.infoS ?: b.infoL ?: "",
                        iconId = b.icon ?: b.fid
                    )
                    if (seen.add(info.uniqueKey) &&
                        (info.name.lowercase().contains(q) ||
                            info.description.lowercase().contains(q) ||
                            info.fid.toString() == q)
                    ) {
                        matches.add(info)
                    }
                }
            }
        }
        return matches
    }

    suspend fun recordRecentBoard(board: BoardInfo) {
        dao.upsertRecentBoard(
            RecentBoardEntity(
                uniqueKey = board.uniqueKey,
                fid = board.fid,
                stid = board.stid,
                name = board.name,
                description = board.description,
                iconId = board.iconId,
                visitedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearRecentBoards() = dao.clearRecentBoards()

    suspend fun toggleFavoriteBoard(board: BoardInfo, currentlyFav: Boolean) {
        if (currentlyFav) {
            dao.deleteFavoriteBoard(board.uniqueKey)
        } else {
            dao.upsertFavoriteBoard(
                FavoriteBoardEntity(
                    uniqueKey = board.uniqueKey,
                    fid = board.fid,
                    stid = board.stid,
                    name = board.name,
                    description = board.description,
                    iconId = board.iconId,
                    sortOrder = dao.favoriteBoardCount()
                )
            )
        }
        // Best-effort sync to official NGA cloud favorites when logged in
        val settings = settingsRepo.settingsFlow.first()
        if (settings.isLoggedIn) {
            runCatching { api.modifyCloudFavoriteBoard(board.fid, board.stid, add = !currentlyFav) }
        }
    }

    suspend fun loadTopicList(
        fid: Int = 0,
        stid: Int = 0,
        page: Int = 1,
        recommend: Boolean = false,
        orderByPostDate: Boolean = false,
        favor: Boolean = false,
        authorId: Int = 0,
        searchPost: Boolean = false,
        searchKey: String = ""
    ): Result<TopicListResult> {
        val rawResult = api.fetchTopicList(
            fid = fid,
            stid = stid,
            page = page,
            recommend = recommend,
            orderByPostDate = orderByPostDate,
            favor = favor,
            authorId = authorId,
            searchPost = searchPost,
            searchKey = searchKey
        )
        return rawResult.map { list ->
            val keywords = dao.getEnabledBlockedKeywords().map { it.keyword.lowercase() }.filter { it.isNotBlank() }
            val blockedUsers = dao.getBlockedUsers()
            val blockedUids = blockedUsers.map { it.uid }.toSet()
            val blockedNames = blockedUsers.map { it.username }.toSet()

            val filtered = list.topics.filter { topic ->
                val hitKeyword = keywords.any { kw -> topic.subject.lowercase().contains(kw) }
                val hitUser = topic.authorId.toString() in blockedUids || topic.author in blockedNames
                !hitKeyword && !hitUser
            }
            val finalList = list.copy(topics = filtered)
            if (page == 1 && searchKey.isBlank()) {
                topicCache["${fid}_${stid}_${recommend}_${orderByPostDate}_${favor}_${authorId}_$searchPost"] = finalList
            }
            finalList
        }
    }

    suspend fun loadThreadDetail(
        tid: Int,
        page: Int = 1,
        authorId: Int = 0,
        pid: Int = 0,
        boardNameHint: String = ""
    ): Result<ThreadDetailResult> {
        val res = api.fetchThreadDetail(tid = tid, page = page, authorId = authorId, pid = pid)
        val domain = settingsRepo.settingsFlow.first().domain
        return res.map { detail ->
            val blockedUids = dao.getBlockedUsers().map { it.uid }.toSet()
            val blockedKeywords = dao.getEnabledBlockedKeywords().map { it.keyword.lowercase() }.filter { it.isNotBlank() }

            // Pre-parse UBB AST + warm emoticon bitmaps off the UI thread so 144Hz scrolling does ZERO regex/IO work
            val (markedFloors, markedHotFloors) = withContext(Dispatchers.Default) {
                fun processFloor(floor: com.zhuang.ngapro.core.data.model.FloorItem): com.zhuang.ngapro.core.data.model.FloorItem {
                    val hitUser = floor.authorId.toString() in blockedUids
                    val hitKw = blockedKeywords.any { kw -> floor.content.lowercase().contains(kw) }
                    val blocks = UbbParser.parse(floor.content, domain)
                    UbbSpannableRenderer.warmEmoticons(context, blocks)
                    val allImgs = (UbbParser.extractImageUrls(blocks) + floor.attachments.map { it.url }).distinct()
                    val resolvedIp = floor.ipLocation.ifBlank { uidIpCache[floor.authorId].orEmpty() }
                    if (resolvedIp.isNotBlank() && floor.authorId > 0) {
                        uidIpCache[floor.authorId] = resolvedIp
                    }
                    return floor.copy(
                        ipLocation = resolvedIp,
                        isBlocked = hitUser || hitKw,
                        parsedBlocks = blocks,
                        allImages = allImgs
                    )
                }
                detail.floors.map(::processFloor) to detail.hotFloors.map(::processFloor)
            }

            if (detail.tid != 0 && detail.subject.isNotBlank()) {
                dao.upsertReadHistory(
                    ReadHistoryEntity(
                        tid = detail.tid,
                        fid = detail.fid,
                        subject = detail.subject,
                        author = detail.author,
                        boardName = boardNameHint.ifBlank { "版面 ${detail.fid}" },
                        replies = (detail.totalRows - 1).coerceAtLeast(0),
                        lastPage = page,
                        visitedAt = System.currentTimeMillis()
                    )
                )
            }
            val finalDetail = detail.copy(floors = markedFloors, hotFloors = markedHotFloors)
            threadCache["${tid}_${page}_$authorId"] = finalDetail
            finalDetail
        }
    }

    suspend fun voteFloor(tid: Int, pid: Int, like: Boolean): Result<VoteFloorResult> =
        api.voteFloor(tid, pid, like)

    suspend fun addFavorite(tid: Int): Result<String> = api.addFavorite(tid)

    suspend fun removeFavorite(tid: Int, page: Int = 1): Result<String> = api.removeFavorite(tid, page)

    suspend fun fetchPostAuth(fid: Int, tid: Int = 0, pid: Int = 0, action: String = "reply", stid: Int = 0): Result<String> =
        api.fetchPostAuth(fid, tid, pid, action, stid)

    suspend fun uploadAttachment(fid: Int, auth: String, fileName: String, bytes: ByteArray): Result<UploadAttachmentResult> =
        api.uploadAttachment(fid, auth, fileName, bytes)

    suspend fun submitPost(
        fid: Int,
        tid: Int = 0,
        pid: Int = 0,
        stid: Int = 0,
        action: String,
        subject: String = "",
        content: String,
        anonymous: Boolean = false,
        attachments: List<UploadAttachmentResult> = emptyList()
    ): Result<String> = api.submitPost(fid, tid, pid, stid, action, subject, content, anonymous, attachments)

    suspend fun submitComment(fid: Int, tid: Int, pid: Int, content: String, anonymous: Boolean = false): Result<String> =
        api.submitComment(fid, tid, pid, content, anonymous)

    suspend fun fetchNotifications(): Result<List<NotificationItem>> = api.fetchNotifications()

    suspend fun clearNotifications(): Result<Unit> = api.clearNotifications()

    suspend fun fetchUserProfile(uid: String): Result<UserProfile> =
        api.fetchUserProfile(uid).onSuccess { p ->
            val id = uid.toIntOrNull() ?: 0
            if (id > 0 && p.ipLocation.isNotBlank()) {
                uidIpCache[id] = p.ipLocation
            }
        }

    suspend fun fetchUserIpLocation(uid: Int): String? {
        if (uid <= 0) return null
        uidIpCache[uid]?.let { return it }
        val profile = api.fetchUserProfile(uid.toString()).getOrNull()
        val ip = profile?.ipLocation?.trim().orEmpty()
        if (ip.isNotBlank()) {
            uidIpCache[uid] = ip
            return ip
        }
        return null
    }

    suspend fun summarizeThread(tid: Int, subject: String, initialDetail: ThreadDetailResult?): Result<String> {
        val settings = settingsRepo.settingsFlow.first()
        val floors = initialDetail?.floors ?: api.fetchThreadDetail(tid, page = 1).getOrThrow().floors
        return aiClient.summarizeThread(
            baseUrl = settings.aiBaseUrl,
            apiKey = settings.aiApiKey,
            model = settings.aiModel,
            subject = subject.ifBlank { initialDetail?.subject.orEmpty() },
            floors = floors
        )
    }

    // Account management
    suspend fun saveAndActivateAccount(uid: String, cid: String, usernameHint: String = ""): Result<UserProfile?> {
        settingsRepo.setActiveAccount(uid, cid, usernameHint.ifBlank { "UID:$uid" })
        val profile = api.fetchUserProfile(uid).getOrNull()
        val finalName = profile?.username?.takeIf { it.isNotBlank() } ?: usernameHint.ifBlank { "UID:$uid" }
        settingsRepo.setActiveAccount(uid, cid, finalName)
        dao.upsertSavedAccount(
            SavedAccountEntity(
                uid = uid,
                cid = cid,
                username = finalName,
                avatarUrl = profile?.avatarUrl.orEmpty(),
                updatedAt = System.currentTimeMillis()
            )
        )
        return Result.success(profile)
    }

    suspend fun switchAccount(account: SavedAccountEntity) {
        settingsRepo.setActiveAccount(account.uid, account.cid, account.username)
    }

    suspend fun removeAccount(uid: String) {
        dao.deleteSavedAccount(uid)
        val current = settingsRepo.settingsFlow.first()
        if (current.activeUid == uid) {
            settingsRepo.clearActiveAccount()
        }
    }

    // Blocklist management
    suspend fun addBlockedKeyword(keyword: String) {
        val trimmed = keyword.trim()
        if (trimmed.isNotEmpty()) {
            dao.insertBlockedKeyword(BlockedKeywordEntity(keyword = trimmed, enabled = true))
        }
    }

    suspend fun toggleBlockedKeyword(id: Long, enabled: Boolean) = dao.setKeywordEnabled(id, enabled)
    suspend fun deleteBlockedKeyword(id: Long) = dao.deleteBlockedKeyword(id)

    suspend fun blockUser(uid: String, username: String) {
        if (uid.isNotBlank()) {
            dao.upsertBlockedUser(BlockedUserEntity(uid = uid, username = username))
        }
    }

    suspend fun unblockUser(uid: String) = dao.deleteBlockedUser(uid)
    suspend fun clearReadHistory() = dao.clearReadHistory()
}
