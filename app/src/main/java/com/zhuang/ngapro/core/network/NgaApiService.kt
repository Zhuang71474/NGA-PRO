package com.zhuang.ngapro.core.network

import com.zhuang.ngapro.core.data.model.AttachmentItem
import com.zhuang.ngapro.core.data.model.CommentItem
import com.zhuang.ngapro.core.data.model.FloorItem
import com.zhuang.ngapro.core.data.model.NotificationItem
import com.zhuang.ngapro.core.data.model.SubBoardInfo
import com.zhuang.ngapro.core.data.model.ThreadDetailResult
import com.zhuang.ngapro.core.data.model.TopicItem
import com.zhuang.ngapro.core.data.model.TopicListResult
import com.zhuang.ngapro.core.data.model.UploadAttachmentResult
import com.zhuang.ngapro.core.data.model.UserProfile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

class NgaApiService(private val http: NgaHttpClient) {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    companion object {
        private const val ATTACH_UPLOAD_URL = "https://img8.nga.cn/attach.php?"
        private const val ATTACH_IMAGE_HOST = "https://img.nga.178.com/attachments"
        private val MUTE_BUFF_IDS = setOf("117", "105")
    }

    suspend fun fetchTopicList(
        fid: Int = 0,
        stid: Int = 0,
        page: Int = 1,
        recommend: Boolean = false,
        orderByPostDate: Boolean = false,
        favor: Boolean = false,
        authorId: Int = 0,
        searchPost: Boolean = false,
        searchKey: String = ""
    ): Result<TopicListResult> = runCatching {
        val sb = StringBuilder("${http.baseDomain()}/thread.php?")
        if (authorId != 0) sb.append("authorid=$authorId&")
        if (searchPost) sb.append("searchpost=1&")
        if (favor) sb.append("favor=1&")
        if (stid != 0) {
            sb.append("stid=$stid&")
        } else if (fid != 0) {
            sb.append("fid=$fid&")
        }
        if (searchKey.isNotBlank()) {
            sb.append("key=${URLEncoder.encode(searchKey, "UTF-8")}&")
        }
        sb.append("page=$page&lite=js&noprefix")
        if (recommend) {
            sb.append("&recommend=1&order_by=postdatedesc&user=1")
        } else if (orderByPostDate) {
            sb.append("&order_by=postdatedesc")
        }

        val raw = http.getGbk(sb.toString())
        parseTopicList(raw, page)
    }

    fun parseTopicList(raw: String, page: Int): TopicListResult {
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        val data = root["data"]?.jsonObject
            ?: throw IllegalStateException(extractErrorMessage(root))

        val forumObj = data["__F"]?.jsonObject
        val forumName = forumObj?.str("name") ?: ""
        val forumFid = forumObj?.int("fid") ?: 0
        val totalRows = data.int("__ROWS")
        val serverTime = root.long("time")

        // Parse sub-boards
        val subBoards = mutableListOf<SubBoardInfo>()
        val subForumsElem = forumObj?.get("sub_forums")
        if (subForumsElem is JsonObject) {
            subForumsElem.entries.forEach { (key, value) ->
                val map = value as? JsonObject ?: return@forEach
                val idVal = map.int("0")
                val name = map.str("1")
                val desc = map.str("2")
                if (name.isNotBlank()) {
                    subBoards.add(
                        SubBoardInfo(
                            fid = if (key.startsWith("t")) 0 else idVal,
                            stid = if (key.startsWith("t")) idVal else 0,
                            name = name,
                            description = desc
                        )
                    )
                }
            }
        }

        // Parse topics
        val topics = mutableListOf<TopicItem>()
        val tObj = data["__T"] as? JsonObject
        if (tObj != null) {
            val sortedKeys = tObj.keys.mapNotNull { it.toIntOrNull() }.sorted()
            for (idx in sortedKeys) {
                val itemObj = tObj[idx.toString()] as? JsonObject ?: continue
                val rawAuthor = itemObj.str("author")
                val isAnony = rawAuthor.startsWith("#anony_") || rawAuthor.startsWith("anony_")
                val author = if (isAnony) NgaJsonCleaner.decodeAnonymousName(rawAuthor) else rawAuthor
                val rawSubject = NgaJsonCleaner.unescapeHtmlEntities(itemObj.str("subject"))
                var tid = itemObj.int("tid")
                val tpcUrl = itemObj.str("tpcurl")
                if (tid == 0 && tpcUrl.contains("tid=")) {
                    tid = Regex("tid=(\\d+)").find(tpcUrl)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                }
                val parentObj = itemObj["parent"] as? JsonObject
                val boardName = parentObj?.str("2").orEmpty().ifBlank { forumName }
                val pObj = itemObj["__P"] as? JsonObject
                val pid = pObj?.int("pid") ?: 0
                val replySnippet = pObj?.str("content")?.let { NgaJsonCleaner.unescapeHtmlEntities(it) }.orEmpty()

                topics.add(
                    TopicItem(
                        tid = tid,
                        fid = itemObj.int("fid").takeIf { it != 0 } ?: forumFid,
                        pid = pid,
                        subject = rawSubject,
                        author = author.ifBlank { "未知用户" },
                        authorId = itemObj.int("authorid"),
                        isAnonymous = isAnony,
                        replies = itemObj.int("replies"),
                        postDate = itemObj.long("postdate"),
                        lastPost = itemObj.long("lastpost"),
                        lastPoster = itemObj.str("lastposter"),
                        boardName = boardName,
                        typeFlags = itemObj.int("type"),
                        titleFont = itemObj.str("titlefont"),
                        recommend = itemObj.int("recommend"),
                        replySnippet = replySnippet
                    )
                )
            }
        }

        return TopicListResult(
            forumName = forumName,
            fid = forumFid,
            totalRows = totalRows,
            page = page,
            topics = topics,
            subBoards = subBoards,
            serverTime = serverTime
        )
    }

    suspend fun fetchThreadDetail(
        tid: Int,
        page: Int = 1,
        authorId: Int = 0,
        pid: Int = 0
    ): Result<ThreadDetailResult> = runCatching {
        val params = buildString {
            append("page=$page&noprefix&v2")
            if (tid != 0) append("&tid=$tid")
            if (pid != 0) append("&pid=$pid")
            if (authorId != 0) append("&authorid=$authorId")
        }
        val url8 = "${http.baseDomain()}/read.php?$params&__output=8"
        val firstTry = runCatching {
            val raw = http.getGbk(url8)
            parseThreadDetail(raw, page)
        }
        if (firstTry.isSuccess) {
            firstTry.getOrThrow()
        } else {
            // Fallback to UTF-8 standard JSON (__output=11) if __output=8 has malformed/truncated payload
            val url11 = "${http.baseDomain()}/read.php?$params&__output=11"
            val rawUtf8 = http.getUtf8(url11)
            parseThreadDetail(rawUtf8, page)
        }
    }

    fun parseThreadDetail(raw: String, page: Int): ThreadDetailResult {
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        val data = root["data"]?.jsonObject
            ?: throw IllegalStateException(extractErrorMessage(root))

        val tObj = data["__T"] as? JsonObject
        val tid = tObj?.int("tid") ?: 0
        val fid = tObj?.int("fid") ?: 0
        val subject = NgaJsonCleaner.unescapeHtmlEntities(tObj?.str("subject").orEmpty())
        val opAuthorId = tObj?.int("authorid") ?: 0
        val opAuthorRaw = tObj?.str("author").orEmpty()
        val opAuthor = if (opAuthorRaw.startsWith("#anony_")) {
            NgaJsonCleaner.decodeAnonymousName(opAuthorRaw)
        } else opAuthorRaw

        val totalRows = data.int("__ROWS")
        val rowsPerPage = data.int("__R__ROWS_PAGE").takeIf { it > 0 } ?: 20
        val rowCount = data.int("__R__ROWS")
        val rObj = data["__R"] as? JsonObject
        val uObj = data["__U"] as? JsonObject
        val groupsObj = uObj?.get("__GROUPS") as? JsonObject

        val floors = mutableListOf<FloorItem>()
        if (rObj != null) {
            val keys = rObj.keys.mapNotNull { it.toIntOrNull() }.sorted()
            for (idx in keys) {
                if (rowCount > 0 && floors.size >= rowCount) break
                val row = rObj[idx.toString()] as? JsonObject ?: continue
                floors.add(parseFloor(row, uObj, groupsObj, tid, fid))
            }
        }

        return ThreadDetailResult(
            tid = tid,
            fid = fid,
            subject = subject,
            authorId = opAuthorId,
            author = opAuthor,
            totalRows = totalRows,
            rowsPerPage = rowsPerPage,
            currentPage = page,
            floors = floors
        )
    }

    private fun parseFloor(
        row: JsonObject,
        uObj: JsonObject?,
        groupsObj: JsonObject?,
        defaultTid: Int,
        defaultFid: Int
    ): FloorItem {
        val pid = row.int("pid")
        val tid = row.int("tid").takeIf { it != 0 } ?: defaultTid
        val fid = row.int("fid").takeIf { it != 0 } ?: defaultFid
        val lou = row.int("lou")
        val authorId = row.int("authorid")
        val userInfo = uObj?.get(authorId.toString()) as? JsonObject

        val rawUserName = userInfo?.str("username").orEmpty().ifBlank { row.str("author") }
        val isAnony = rawUserName.startsWith("#anony_") || rawUserName.startsWith("anony_")
        val author = if (isAnony) NgaJsonCleaner.decodeAnonymousName(rawUserName) else rawUserName.ifBlank { "UID:$authorId" }
        val avatar = NgaJsonCleaner.parseAvatarUrl(userInfo?.str("avatar"))
        val memberId = userInfo?.str("memberid").orEmpty()
        val memberGroup = (groupsObj?.get(memberId) as? JsonObject)?.str("0").orEmpty()
        val rvrc = userInfo?.str("rvrc")?.toFloatOrNull()?.div(10f) ?: 0f
        val postCount = userInfo?.str("postnum").orEmpty()
        val signature = userInfo?.str("signature").orEmpty()
        val buffsObj = userInfo?.get("buffs") as? JsonObject
        val isMuted = buffsObj?.keys?.any { it in MUTE_BUFF_IDS } == true

        val rawContent = row.str("content").ifBlank { row.str("subject") }
        val resolvedContent = NgaJsonCleaner.resolveDiceRolls(rawContent, authorId, tid, pid)
        val postTimestamp = row.long("postdatetimestamp")
        val postDate = if (postTimestamp > 0L) {
            NgaJsonCleaner.formatRelativeTime(postTimestamp)
        } else {
            row.str("postdate")
        }

        val fromClient = row.str("from_client")
        val clientCode = fromClient.substringBefore(" ").trim()
        val clientModel = when (clientCode) {
            "1", "7", "101" -> "ios"
            "8", "100" -> "android"
            "9", "103" -> "wp"
            else -> if (fromClient.isNotBlank()) "other" else ""
        }

        // Attachments
        val attachments = mutableListOf<AttachmentItem>()
        val attachObj = row["attachs"] as? JsonObject
        attachObj?.values?.forEach { elem ->
            val a = elem as? JsonObject ?: return@forEach
            val attachUrl = a.str("attachurl")
            if (attachUrl.isNotBlank()) {
                val full = if (attachUrl.startsWith("http")) attachUrl else "$ATTACH_IMAGE_HOST/$attachUrl"
                val thumbFlag = a.int("thumb")
                val thumb = if (thumbFlag == 1 && !full.endsWith(".gif", ignoreCase = true)) {
                    "$full.medium.jpg"
                } else full
                attachments.add(
                    AttachmentItem(
                        url = full.replaceFirst("http://", "https://"),
                        thumbUrl = thumb.replaceFirst("http://", "https://"),
                        name = a.str("name"),
                        type = a.str("type").ifBlank { "img" }
                    )
                )
            }
        }

        // Comments (贴条)
        val comments = mutableListOf<CommentItem>()
        val commentObj = row["comment"] as? JsonObject
        if (commentObj != null) {
            val cKeys = commentObj.keys.mapNotNull { it.toIntOrNull() }.sorted()
            for (ck in cKeys) {
                val cRow = commentObj[ck.toString()] as? JsonObject ?: continue
                val cAuthorId = cRow.int("authorid")
                val cUser = uObj?.get(cAuthorId.toString()) as? JsonObject
                val cNameRaw = cUser?.str("username").orEmpty().ifBlank { "UID:$cAuthorId" }
                val cName = if (cNameRaw.startsWith("#anony_")) NgaJsonCleaner.decodeAnonymousName(cNameRaw) else cNameRaw
                comments.add(
                    CommentItem(
                        pid = cRow.int("pid"),
                        author = cName,
                        authorId = cAuthorId,
                        avatarUrl = NgaJsonCleaner.parseAvatarUrl(cUser?.str("avatar")),
                        content = NgaJsonCleaner.unescapeHtmlEntities(cRow.str("content")),
                        postDate = cRow.str("postdate")
                    )
                )
            }
        }

        // Hot reply PIDs
        val hotReplies = row.str("17")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        return FloorItem(
            pid = pid,
            tid = tid,
            fid = fid,
            lou = lou,
            author = author,
            authorId = authorId,
            isAnonymous = isAnony,
            avatarUrl = avatar,
            memberGroup = memberGroup,
            reputation = rvrc,
            postCount = postCount,
            isMuted = isMuted,
            subject = NgaJsonCleaner.unescapeHtmlEntities(row.str("subject")),
            content = resolvedContent,
            postDate = postDate,
            postTimestamp = postTimestamp,
            alterInfo = row.str("alterinfo"),
            signature = signature,
            score = row.int("score"),
            score2 = row.int("score_2"),
            fromClient = fromClient,
            fromClientModel = clientModel,
            attachments = attachments,
            comments = comments,
            hotReplyPids = hotReplies
        )
    }

    suspend fun fetchPostAuth(
        fid: Int,
        tid: Int = 0,
        pid: Int = 0,
        action: String = "reply",
        stid: Int = 0
    ): Result<String> = runCatching {
        val sb = StringBuilder("${http.baseDomain()}/post.php?fid=$fid&lite=js&action=$action")
        if (tid != 0) sb.append("&tid=$tid")
        if (pid != 0) sb.append("&pid=$pid")
        if (stid != 0) sb.append("&stid=$stid")
        val raw = http.postFormGbk(sb.toString(), "")
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        val auth = root["data"]?.jsonObject?.str("auth").orEmpty()
        if (auth.isBlank()) throw IllegalStateException("获取发帖授权码失败，请先登录 NGA 账号")
        auth
    }

    suspend fun uploadAttachment(
        fid: Int,
        auth: String,
        fileName: String,
        bytes: ByteArray
    ): Result<UploadAttachmentResult> = runCatching {
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "attachment_file1",
                fileName,
                bytes.toRequestBody("image/jpeg".toMediaType())
            )
            .addFormDataPart("attachment_file1_url_utf8_name", fileName)
            .addFormDataPart("fid", fid.toString())
            .addFormDataPart("auth", auth)
            .addFormDataPart("func", "upload")
            .addFormDataPart("v2", "1")
            .addFormDataPart("lite", "js")
            .addFormDataPart("attachment_file1_auto_size", "")
            .addFormDataPart("attachment_file1_watermark", "")
            .addFormDataPart("attachment_file1_dscp", "")
            .addFormDataPart("attachment_file1_img", "1")
            .addFormDataPart("origin_domain", "bbs.ngacn.cc")
            .build()

        val raw = http.postMultipart(ATTACH_UPLOAD_URL, body)
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        val data = root["data"]?.jsonObject
            ?: throw IllegalStateException(extractErrorMessage(root))
        UploadAttachmentResult(
            attachments = data.str("attachments"),
            attachmentsCheck = data.str("attachments_check"),
            url = data.str("url")
        )
    }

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
    ): Result<String> = runCatching {
        val sb = StringBuilder("step=2")
        sb.append("&post_content=").append(URLEncoder.encode(content, "GBK"))
        if (pid != 0) sb.append("&pid=$pid")
        if (tid != 0) sb.append("&tid=$tid")
        sb.append("&action=$action")
        if (subject.isNotBlank()) {
            sb.append("&post_subject=").append(URLEncoder.encode(subject, "GBK"))
        }
        if (fid != 0) sb.append("&fid=$fid")
        if (stid != 0) sb.append("&stid=$stid")
        if (anonymous) sb.append("&anony=1")
        if (attachments.isNotEmpty()) {
            val tab = URLEncoder.encode("\t", "GBK")
            val att = attachments.joinToString("") { "$tab${it.attachments}" }
            val chk = attachments.joinToString("") { "$tab${it.attachmentsCheck}" }
            sb.append("&attachments=").append(att).append("&attachments_check=").append(chk)
        }
        val html = http.postFormGbk("${http.baseDomain()}/post.php?", sb.toString())
        val startTag = "<span style='color:#aaa'>&gt;</span>"
        val start = html.indexOf(startTag)
        val msg = if (start >= 0) {
            val s = start + startTag.length
            val end = html.indexOf("<br/>", s)
            if (end > s) html.substring(s, end).trim() else "发帖已提交"
        } else if (html.contains("发贴完毕") || html.contains("发帖完毕")) {
            "发贴完毕"
        } else {
            throw IllegalStateException("提交失败，请检查登录状态或发言权限")
        }
        if (msg.contains("发贴完毕") || msg.contains("发帖完毕") || msg.contains("@提醒")) {
            msg
        } else {
            throw IllegalStateException(msg)
        }
    }

    suspend fun submitComment(
        fid: Int,
        tid: Int,
        pid: Int,
        content: String,
        anonymous: Boolean = false
    ): Result<String> = runCatching {
        val fields = linkedMapOf(
            "post_content" to content,
            "tid" to tid.toString(),
            "pid" to pid.toString(),
            "fid" to fid.toString(),
            "nojump" to "1",
            "step" to "2",
            "action" to "reply",
            "comment" to "1",
            "lite" to "htmljs"
        )
        if (anonymous) fields["anony"] = "1"
        val html = http.postFormFieldsGbk("${http.baseDomain()}/post.php", fields)
        if (html.contains("发贴完毕") || html.contains("发帖完毕")) "贴条成功"
        else throw IllegalStateException("贴条失败，请确认登录及权限")
    }

    suspend fun voteFloor(tid: Int, pid: Int, like: Boolean): Result<String> = runCatching {
        val fields = mapOf(
            "__lib" to "topic_recommend",
            "__act" to "add",
            "raw" to "3",
            "__output" to "8",
            "tid" to tid.toString(),
            "pid" to pid.toString(),
            "value" to if (like) "1" else "-1"
        )
        val raw = http.postFormFieldsGbk("${http.baseDomain()}/nuke.php", fields)
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        val msg = root["data"]?.jsonObject?.str("0")
        if (!msg.isNullOrBlank()) msg else extractErrorMessage(root)
    }

    suspend fun addFavorite(tid: Int): Result<String> = runCatching {
        val url = "${http.baseDomain()}/nuke.php?__lib=topic_favor&lite=js&noprefix&__act=topic_favor&action=add&tid=$tid"
        val raw = http.postFormGbk(url, "")
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        root["data"]?.jsonObject?.str("0").takeIf { !it.isNullOrBlank() } ?: "已加入收藏"
    }

    suspend fun removeFavorite(tid: Int, page: Int = 1): Result<String> = runCatching {
        val fields = mapOf(
            "__lib" to "topic_favor",
            "__act" to "topic_favor",
            "__output" to "8",
            "action" to "del",
            "page" to page.toString(),
            "tidarray" to tid.toString()
        )
        val raw = http.postFormFieldsGbk("${http.baseDomain()}/nuke.php", fields)
        if (raw.contains("操作成功")) "已取消收藏" else "取消收藏失败"
    }

    suspend fun fetchNotifications(): Result<List<NotificationItem>> = runCatching {
        val url = "${http.baseDomain()}/nuke.php?__lib=noti&__output=8&__act=get_all"
        val raw = http.getGbk(url)
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        val container = root["data"]?.jsonObject?.get("0")?.jsonObject ?: return@runCatching emptyList()
        val unread = container.int("unread") > 0
        val result = mutableListOf<NotificationItem>()

        container["0"]?.let { arr ->
            if (arr is kotlinx.serialization.json.JsonArray) {
                arr.forEach { elem ->
                    val o = elem as? JsonObject ?: return@forEach
                    result.add(
                        NotificationItem(
                            type = o.int("0"),
                            fromUid = o.str("1"),
                            fromUser = o.str("2"),
                            subject = NgaJsonCleaner.unescapeHtmlEntities(o.str("5")),
                            tid = o.int("6"),
                            pid = o.int("7").takeIf { it != 0 } ?: o.int("8"),
                            timestamp = o.long("9"),
                            unread = unread
                        )
                    )
                }
            }
        }
        container["1"]?.let { arr ->
            if (arr is kotlinx.serialization.json.JsonArray) {
                arr.forEach { elem ->
                    val o = elem as? JsonObject ?: return@forEach
                    result.add(
                        NotificationItem(
                            type = o.int("0"),
                            fromUid = o.str("1"),
                            fromUser = o.str("2"),
                            subject = "站内私信消息",
                            tid = 0,
                            pid = 0,
                            timestamp = o.long("9"),
                            unread = unread
                        )
                    )
                }
            }
        }
        result.sortedByDescending { it.timestamp }
    }

    suspend fun clearNotifications(): Result<Unit> = runCatching {
        http.postFormGbk("${http.baseDomain()}/nuke.php?__lib=noti&raw=3&__act=del", "")
    }

    suspend fun fetchUserProfile(uid: String): Result<UserProfile> = runCatching {
        val query = "uid=$uid"
        val url = "${http.baseDomain()}/nuke.php?__lib=ucp&__act=get&lite=js&noprefix&$query"
        val raw = http.getGbk(
            url,
            extraHeaders = mapOf("Referer" to "${http.baseDomain()}/nuke.php?func=ucp&lite=jsx&$query")
        )
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        val root = json.parseToJsonElement(cleaned).jsonObject
        val dataObj = root["data"]?.jsonObject?.get("0")?.jsonObject
            ?: throw IllegalStateException(extractErrorMessage(root))
        UserProfile(
            uid = dataObj.str("uid").ifBlank { uid },
            username = dataObj.str("username"),
            avatarUrl = NgaJsonCleaner.parseAvatarUrl(dataObj.str("avatar")),
            group = dataObj.str("group"),
            fame = dataObj.str("fame").ifBlank { "0" },
            postCount = dataObj.str("posts").ifBlank { "0" },
            money = dataObj.str("money").ifBlank { "0" },
            registerDate = dataObj.long("regdate").takeIf { it > 0 }?.let {
                NgaJsonCleaner.formatRelativeTime(it)
            }.orEmpty(),
            signature = NgaJsonCleaner.unescapeHtmlEntities(dataObj.str("sign"))
        )
    }

    private fun extractErrorMessage(root: JsonObject): String {
        val err = root["error"] as? JsonObject
        val errMsg = err?.str("0")
        if (!errMsg.isNullOrBlank()) return NgaJsonCleaner.unescapeHtmlEntities(errMsg)
        val dataMsg = root["data"]?.jsonObject?.get("__MESSAGE")
        if (dataMsg is JsonObject) {
            val m = dataMsg.str("1").ifBlank { dataMsg.str("0") }
            if (m.isNotBlank()) return NgaJsonCleaner.unescapeHtmlEntities(m)
        }
        return "加载失败，请检查网络连接或重新登录 NGA"
    }

    private fun JsonObject.str(key: String): String {
        val el: JsonElement = this[key] ?: return ""
        return (el as? JsonPrimitive)?.contentOrNull ?: ""
    }

    private fun JsonObject.int(key: String): Int {
        val el: JsonElement = this[key] ?: return 0
        val p = el as? JsonPrimitive ?: return 0
        return p.intOrNull ?: p.contentOrNull?.toIntOrNull() ?: 0
    }

    private fun JsonObject.long(key: String): Long {
        val el: JsonElement = this[key] ?: return 0L
        val p = el as? JsonPrimitive ?: return 0L
        return p.longOrNull ?: p.contentOrNull?.toLongOrNull() ?: 0L
    }
}
