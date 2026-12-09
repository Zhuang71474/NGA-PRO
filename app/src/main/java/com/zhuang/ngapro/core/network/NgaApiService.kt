package com.zhuang.ngapro.core.network

import com.alibaba.fastjson.JSON
import com.alibaba.fastjson.JSONArray
import com.alibaba.fastjson.JSONObject
import com.zhuang.ngapro.core.data.model.AttachmentItem
import com.zhuang.ngapro.core.data.model.BoardCategoryJson
import com.zhuang.ngapro.core.data.model.BoardInfo
import com.zhuang.ngapro.core.data.model.BoardItemJson
import com.zhuang.ngapro.core.data.model.BoardSubGroupJson
import com.zhuang.ngapro.core.data.model.CommentItem
import com.zhuang.ngapro.core.data.model.FloorItem
import com.zhuang.ngapro.core.data.model.NotificationItem
import com.zhuang.ngapro.core.data.model.SubBoardInfo
import com.zhuang.ngapro.core.data.model.ThreadDetailResult
import com.zhuang.ngapro.core.data.model.TopicItem
import com.zhuang.ngapro.core.data.model.TopicListResult
import com.zhuang.ngapro.core.data.model.UploadAttachmentResult
import com.zhuang.ngapro.core.data.model.UserProfile
import com.zhuang.ngapro.core.data.model.VoteFloorResult
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NgaApiService(private val http: NgaHttpClient) {

    companion object {
        private const val ATTACH_UPLOAD_URL = "https://img8.nga.cn/attach.php?"
        private const val ATTACH_IMAGE_HOST = "https://img.nga.cn/attachments"
        private val MUTE_BUFF_IDS = setOf("117", "105")
    }

    /**
     * Exact upstream AndroidNGA FastJson parser — tolerates unquoted keys, single quotes,
     * raw control chars, trailing commas, and NGA PHP quirks natively.
     */
    private fun parseObject(raw: String): JSONObject {
        val cleaned = NgaJsonCleaner.cleanRawJson(raw)
        if (cleaned.isBlank()) throw IllegalStateException("服务器返回空内容，请重试")
        return JSON.parseObject(cleaned)
            ?: throw IllegalStateException("数据解析为空，请稍后重试或切换域名")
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

        val url = sb.toString()
        val first = runCatching { parseTopicList(http.getGbk(url), page) }
        if (first.isSuccess) first.getOrThrow() else parseTopicList(http.getGbk(url), page)
    }

    fun parseTopicList(raw: String, page: Int): TopicListResult {
        val root = parseObject(raw)
        val data = root.obj("data") ?: throw IllegalStateException(extractErrorMessage(root))

        val forumObj = data.obj("__F")
        val forumName = forumObj?.str("name") ?: ""
        val forumFid = forumObj?.int("fid") ?: 0
        val totalRows = data.int("__ROWS")
        val serverTime = root.long("time")

        val subBoards = mutableListOf<SubBoardInfo>()
        forumObj?.obj("sub_forums")?.forEach { (key, value) ->
            runCatching {
                val map = value as? JSONObject ?: return@forEach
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

        val topics = mutableListOf<TopicItem>()
        val tObj = data.obj("__T")
        if (tObj != null) {
            val sortedKeys = tObj.keys.mapNotNull { it.toIntOrNull() }.sorted()
            for (idx in sortedKeys) {
                runCatching {
                    val itemObj = tObj.obj(idx.toString()) ?: return@runCatching
                    val rawAuthor = itemObj.str("author")
                    val isAnony = rawAuthor.startsWith("#anony_") || rawAuthor.startsWith("anony_")
                    val author = if (isAnony) NgaJsonCleaner.decodeAnonymousName(rawAuthor) else rawAuthor
                    val rawSubject = NgaJsonCleaner.unescapeHtmlEntities(itemObj.str("subject"))
                    var tid = itemObj.int("tid")
                    val tpcUrl = itemObj.str("tpcurl")
                    if (tid == 0 && tpcUrl.contains("tid=")) {
                        tid = Regex("tid=(\\d+)").find(tpcUrl)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                    }
                    val parentObj = itemObj.obj("parent")
                    val boardName = parentObj?.str("2").orEmpty().ifBlank { forumName }
                    val pObj = itemObj.obj("__P")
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
        val baseQuery = buildString {
            append("page=$page")
            if (tid != 0) append("&tid=$tid")
            if (pid != 0) append("&pid=$pid")
            if (authorId != 0) append("&authorid=$authorId")
        }
        val primaryHost = http.baseDomain()
        val failoverHost = if (primaryHost.contains("ngabbs.com")) "https://bbs.nga.cn" else "https://ngabbs.com"
        val (uid, cid) = http.activeCredentials()
        val authFields = if (uid.isNotBlank() && cid.isNotBlank()) {
            mapOf("access_uid" to uid, "access_token" to cid)
        } else {
            emptyMap()
        }

        val wpHeaders = mapOf(
            "User-Agent" to NgaHttpClient.READ_WP_USER_AGENT,
            "X-User-Agent" to NgaHttpClient.READ_WP_USER_AGENT
        )

        // Attempt 1: fast JSON (__output=8, GB18030) with sanitized control-char escaping + WP UA
        val url8 = "$primaryHost/read.php?$baseQuery&__output=8&noprefix&v2"
        val firstTry = runCatching { parseThreadDetail(http.getGbk(url8, wpHeaders), page) }
        if (firstTry.isSuccess && firstTry.getOrThrow().floors.isNotEmpty()) return@runCatching firstTry.getOrThrow()

        // Attempt 2: Plain Web HTML (`GET read.php?tid=...&page=...`) — immune to NGA PHP JSON/XML mid-post truncation!
        val urlHtml = "$primaryHost/read.php?$baseQuery"
        val webTry = runCatching { parseThreadDetailHtml(http.getGbk(urlHtml), page, tid) }
        if (webTry.isSuccess && webTry.getOrThrow().floors.isNotEmpty()) return@runCatching webTry.getOrThrow()

        // Attempt 3: MNGA's POST compact XML (`lite=xml&__output=10&__inchst=UTF8`) + truncated-XML auto-repair
        val urlXml10 = "$primaryHost/read.php?$baseQuery&lite=xml&__output=10&__inchst=UTF8"
        val xmlTry = runCatching {
            parseThreadDetailXml(http.postFormFieldsUtf8(urlXml10, authFields, wpHeaders), page)
        }
        if (xmlTry.isSuccess && xmlTry.getOrThrow().floors.isNotEmpty()) return@runCatching xmlTry.getOrThrow()

        // Attempt 4: Failover host Web HTML + JSON
        val failoverHtmlUrl = "$failoverHost/read.php?$baseQuery"
        val failoverHtmlTry = runCatching { parseThreadDetailHtml(http.getGbk(failoverHtmlUrl), page, tid) }
        if (failoverHtmlTry.isSuccess && failoverHtmlTry.getOrThrow().floors.isNotEmpty()) return@runCatching failoverHtmlTry.getOrThrow()

        val failoverUrl11 = "$failoverHost/read.php?$baseQuery&__output=11&noprefix&v2"
        val failover11Try = runCatching { parseThreadDetail(http.getUtf8(failoverUrl11, wpHeaders), page) }
        if (failover11Try.isSuccess && failover11Try.getOrThrow().floors.isNotEmpty()) return@runCatching failover11Try.getOrThrow()

        val e1 = firstTry.exceptionOrNull()?.message?.take(42).orEmpty()
        val e2 = webTry.exceptionOrNull()?.message?.take(42).orEmpty()
        val e3 = xmlTry.exceptionOrNull()?.message?.take(42).orEmpty()
        throw IllegalStateException("帖子解析失败，点击重试\nJSON:$e1\nHTML:$e2 | XML:$e3")
    }

    fun parseThreadDetail(raw: String, page: Int): ThreadDetailResult {
        val root = parseObject(raw)
        return parseThreadDetailObject(root, page)
    }

    fun parseThreadDetailXml(rawXml: String, page: Int): ThreadDetailResult {
        val root = NgaReaderXmlParser.parseToRootObject(rawXml)
        return parseThreadDetailObject(root, page)
    }

    fun parseThreadDetailHtml(rawHtml: String, page: Int, fallbackTid: Int = 0): ThreadDetailResult {
        val root = NgaWebHtmlParser.parseToRootObject(rawHtml, fallbackTid)
        return parseThreadDetailObject(root, page)
    }

    private fun parseThreadDetailObject(root: JSONObject, page: Int): ThreadDetailResult {
        val data = root.obj("data") ?: throw IllegalStateException(extractErrorMessage(root))

        val tObj = data.obj("__T")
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
        val rObj = data.obj("__R")
        val uObj = data.obj("__U")
        val groupsObj = uObj?.obj("__GROUPS")
        val medalsObj = uObj?.obj("__MEDALS")

        val floors = mutableListOf<FloorItem>()
        val extraHotByPid = mutableMapOf<Int, FloorItem>()
        if (rObj != null) {
            val keys = rObj.keys.mapNotNull { it.toIntOrNull() }.sorted()
            for (idx in keys) {
                runCatching {
                    val row = rObj.obj(idx.toString()) ?: return@runCatching
                    val parsed = parseFloor(row, uObj, groupsObj, medalsObj, tid, fid)
                    if (rowCount > 0 && floors.size >= rowCount) {
                        extraHotByPid[parsed.pid] = parsed
                    } else {
                        floors.add(parsed)
                    }
                }
            }
        }

        // Resolve hot replies (神评) from main floor `17` PID list or `__R__HOT`
        val hotFloors = mutableListOf<FloorItem>()
        val allByPid = (floors.associateBy { it.pid } + extraHotByPid)
        val mainHotPids = floors.firstOrNull { it.lou == 0 }?.hotReplyPids.orEmpty()
        for (pidStr in mainHotPids) {
            val hotPid = pidStr.toIntOrNull() ?: continue
            allByPid[hotPid]?.let { if (hotFloors.none { h -> h.pid == it.pid }) hotFloors.add(it) }
        }
        val rHotObj = data.obj("__R__HOT")
        if (rHotObj != null) {
            rHotObj.keys.mapNotNull { it.toIntOrNull() }.sorted().forEach { idx ->
                runCatching {
                    val row = rHotObj.obj(idx.toString()) ?: return@runCatching
                    val parsed = parseFloor(row, uObj, groupsObj, medalsObj, tid, fid)
                    if (hotFloors.none { it.pid == parsed.pid }) hotFloors.add(parsed)
                }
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
            floors = floors,
            hotFloors = hotFloors
        )
    }

    private fun parseFloor(
        row: JSONObject,
        uObj: JSONObject?,
        groupsObj: JSONObject?,
        medalsObj: JSONObject?,
        defaultTid: Int,
        defaultFid: Int
    ): FloorItem {
        val pid = row.int("pid")
        val tid = row.int("tid").takeIf { it != 0 } ?: defaultTid
        val fid = row.int("fid").takeIf { it != 0 } ?: defaultFid
        val lou = row.int("lou")
        val authorId = row.int("authorid")
        val userInfo = uObj?.obj(authorId.toString())

        val rawUserName = userInfo?.str("username").orEmpty().ifBlank { row.str("author") }
        val isAnony = rawUserName.startsWith("#anony_") || rawUserName.startsWith("anony_")
        val author = if (isAnony) NgaJsonCleaner.decodeAnonymousName(rawUserName) else rawUserName.ifBlank { "UID:$authorId" }
        val avatar = NgaJsonCleaner.parseAvatarUrl(userInfo?.str("avatar"))
        val memberId = userInfo?.str("memberid").orEmpty()
        val memberGroup = groupsObj?.obj(memberId)?.str("0").orEmpty()
        val rvrc = userInfo?.str("rvrc")?.toFloatOrNull()?.div(10f) ?: 0f
        val postCount = userInfo?.str("postnum").orEmpty()
        val regDate = formatUnixDate(userInfo?.long("regdate") ?: 0L)
        val lastActiveDate = (userInfo?.long("thisvisit") ?: 0L).takeIf { it > 0L }?.let {
            NgaJsonCleaner.formatRelativeTime(it)
        }.orEmpty()
        val moneyText = formatCopperMoney(userInfo?.long("money") ?: 0L)
        val ipLocation = row.str("ipLoc").ifBlank {
            row.str("ip_loc").ifBlank {
                userInfo?.str("ipLoc").orEmpty().ifBlank {
                    userInfo?.str("ip_loc").orEmpty().ifBlank { userInfo?.str("loc").orEmpty() }
                }
            }
        }.trim()
        val honor = cleanHonor(userInfo?.str("honor").orEmpty())
        val medals = resolveMedals(userInfo?.str("medal").orEmpty(), medalsObj)
        val signature = NgaJsonCleaner.unescapeHtmlEntities(userInfo?.str("signature").orEmpty())
        val buffsObj = userInfo?.obj("buffs")
        val muteTime = userInfo?.long("mute_time") ?: 0L
        val yz = userInfo?.str("yz").orEmpty()
        val isMuted = muteTime > (System.currentTimeMillis() / 1000L) ||
            buffsObj?.keys?.any { it in MUTE_BUFF_IDS } == true
        val isNuked = yz == "-1" || yz == "-2" || buffsObj?.containsKey("99") == true

        val rawContent = row.str("content").ifBlank { row.str("subject") }
        val resolvedContent = NgaJsonCleaner.resolveDiceRolls(rawContent, authorId, tid, pid)
        val postTimestamp = row.long("postdatetimestamp")
        val postDate = if (postTimestamp > 0L) {
            NgaJsonCleaner.formatRelativeTime(postTimestamp)
        } else {
            row.str("postdate")
        }

        val fromClient = NgaJsonCleaner.unescapeHtmlEntities(row.str("from_client")).trim()
        val (clientModel, clientLabel) = parseClientDevice(fromClient)

        val attachments = mutableListOf<AttachmentItem>()
        row.obj("attachs")?.values?.forEach { elem ->
            runCatching {
                val a = elem as? JSONObject ?: return@forEach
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
        }

        val comments = mutableListOf<CommentItem>()
        val commentObj = row.obj("comment")
        if (commentObj != null) {
            val cKeys = commentObj.keys.mapNotNull { it.toIntOrNull() }.sorted()
            for (ck in cKeys) {
                runCatching {
                    val cRow = commentObj.obj(ck.toString()) ?: return@runCatching
                    val cAuthorId = cRow.int("authorid")
                    val cUser = uObj?.obj(cAuthorId.toString())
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
        }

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
            regDate = regDate,
            lastActiveDate = lastActiveDate,
            ipLocation = ipLocation,
            moneyText = moneyText,
            honor = honor,
            medals = medals,
            isMuted = isMuted,
            isNuked = isNuked,
            subject = NgaJsonCleaner.unescapeHtmlEntities(row.str("subject")),
            content = resolvedContent,
            postDate = postDate,
            postTimestamp = postTimestamp,
            alterInfo = row.str("alterinfo"),
            signature = signature,
            score = row.int("score"),
            score2 = kotlin.math.abs(row.int("score_2").takeIf { it != 0 } ?: row.int("score2")),
            fromClient = fromClient,
            fromClientModel = clientModel,
            clientDeviceLabel = clientLabel,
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
        val root = parseObject(raw)
        val auth = root.obj("data")?.str("auth").orEmpty()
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
        val root = parseObject(raw)
        val data = root.obj("data") ?: throw IllegalStateException(extractErrorMessage(root))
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

    suspend fun voteFloor(tid: Int, pid: Int, like: Boolean): Result<VoteFloorResult> = runCatching {
        val fields = mapOf(
            "__lib" to "topic_recommend",
            "__act" to "add",
            "raw" to "3",
            "__output" to "8",
            "tid" to tid.toString(),
            "pid" to pid.toString(),
            "value" to if (like) "1" else "-1"
        )
        val raw = http.postFormFieldsGbk(
            "${http.baseDomain()}/nuke.php",
            fields,
            extraHeaders = mapOf("Referer" to "${http.baseDomain()}/read.php?tid=$tid")
        )
        parseVoteResult(raw, like)
    }

    fun parseVoteResult(raw: String, like: Boolean): VoteFloorResult {
        val root = parseObject(raw)
        if (root.obj("error") != null) {
            throw IllegalStateException(extractErrorMessage(root))
        }
        val data = root.obj("data") ?: throw IllegalStateException(extractErrorMessage(root))
        val msg = NgaJsonCleaner.unescapeHtmlEntities(data.str("0")).ifBlank { "操作成功" }
        val rawDelta = data.str("1").trim().toIntOrNull()
        val delta = rawDelta ?: if (like) 1 else -1
        return VoteFloorResult(message = msg, delta = delta)
    }

    suspend fun addFavorite(tid: Int): Result<String> = runCatching {
        val url = "${http.baseDomain()}/nuke.php?__lib=topic_favor&lite=js&noprefix&__act=topic_favor&action=add&tid=$tid"
        val raw = http.postFormGbk(url, "")
        val root = parseObject(raw)
        root.obj("data")?.str("0").takeIf { !it.isNullOrBlank() } ?: "已加入收藏"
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
        val root = parseObject(raw)
        val container = root.obj("data")?.obj("0") ?: return@runCatching emptyList()
        val unread = container.int("unread") > 0
        val result = mutableListOf<NotificationItem>()

        container.arr("0")?.forEach { elem ->
            runCatching {
                val o = elem as? JSONObject ?: return@forEach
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
        container.arr("1")?.forEach { elem ->
            runCatching {
                val o = elem as? JSONObject ?: return@forEach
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
        result.sortedByDescending { it.timestamp }
    }

    suspend fun clearNotifications(): Result<Unit> = runCatching {
        http.postFormGbk("${http.baseDomain()}/nuke.php?__lib=noti&raw=3&__act=del", "")
    }

    suspend fun fetchOfficialCategories(): Result<List<BoardCategoryJson>> = runCatching {
        val url = "${http.baseDomain()}/app_api.php?__lib=home&__act=category&__output=8"
        val raw = http.getGbk(url)
        parseOfficialCategories(raw)
    }

    fun parseOfficialCategories(raw: String): List<BoardCategoryJson> {
        val root = parseObject(raw)
        val data = root.obj("data") ?: return emptyList()
        val categories = mutableListOf<BoardCategoryJson>()
        val catKeys = data.keys.sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
        for (catKey in catKeys) {
            val catObj = data.obj(catKey) ?: continue
            val catName = NgaJsonCleaner.unescapeHtmlEntities(catObj.str("name")).ifBlank { catKey }
            val groupsObj = catObj.obj("groups") ?: continue
            val subGroups = mutableListOf<BoardSubGroupJson>()
            val gKeys = groupsObj.keys.sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
            for (gKey in gKeys) {
                val gObj = groupsObj.obj(gKey) ?: continue
                val gName = NgaJsonCleaner.unescapeHtmlEntities(gObj.str("name")).ifBlank { catName }
                val forumsObj = gObj.obj("forums") ?: continue
                val items = mutableListOf<BoardItemJson>()
                val fKeys = forumsObj.keys.sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }
                for (fKey in fKeys) {
                    val fObj = forumsObj.obj(fKey) ?: continue
                    val fid = fObj.int("fid")
                    val stid = fObj.int("stid")
                    val name = NgaJsonCleaner.unescapeHtmlEntities(fObj.str("name"))
                    if (name.isBlank() || (fid == 0 && stid == 0)) continue
                    val icon = fObj.int("icon").takeIf { it != 0 } ?: fid
                    items.add(
                        BoardItemJson(
                            fid = fid,
                            stid = stid,
                            name = name,
                            info = NgaJsonCleaner.unescapeHtmlEntities(fObj.str("info")),
                            icon = icon
                        )
                    )
                }
                if (items.isNotEmpty()) {
                    subGroups.add(BoardSubGroupJson(name = gName, content = items))
                }
            }
            if (subGroups.isNotEmpty()) {
                categories.add(BoardCategoryJson(id = catKey, name = catName, sub = subGroups))
            }
        }
        return categories
    }

    suspend fun fetchCloudFavoriteBoards(): Result<List<BoardInfo>> = runCatching {
        val fields = mapOf(
            "__lib" to "forum_favor2",
            "__act" to "forum_favor",
            "action" to "get",
            "__output" to "8",
            "raw" to "3"
        )
        val raw = http.postFormFieldsGbk("${http.baseDomain()}/nuke.php", fields)
        parseCloudFavoriteBoards(raw)
    }

    fun parseCloudFavoriteBoards(raw: String): List<BoardInfo> {
        val root = parseObject(raw)
        val data = root.obj("data") ?: return emptyList()
        val container = data.obj("0") ?: data
        val boards = mutableListOf<BoardInfo>()
        val seen = mutableSetOf<String>()

        fun addFromObj(obj: JSONObject) {
            val fid = obj.int("fid")
            val stid = obj.int("stid")
            val name = NgaJsonCleaner.unescapeHtmlEntities(obj.str("name"))
            if (name.isBlank() || (fid == 0 && stid == 0)) return
            val info = BoardInfo(
                fid = fid,
                stid = stid,
                name = name,
                description = NgaJsonCleaner.unescapeHtmlEntities(obj.str("info")),
                iconId = obj.int("icon").takeIf { it != 0 } ?: fid
            )
            if (seen.add(info.uniqueKey)) boards.add(info)
        }

        val arr = data.arr("0")
        if (arr != null) {
            arr.forEach { elem -> (elem as? JSONObject)?.let(::addFromObj) }
        } else {
            container.keys.sortedBy { it.toIntOrNull() ?: Int.MAX_VALUE }.forEach { k ->
                container.obj(k)?.let(::addFromObj)
            }
        }
        return boards
    }

    suspend fun modifyCloudFavoriteBoard(fid: Int, stid: Int = 0, add: Boolean): Result<Boolean> = runCatching {
        val fields = linkedMapOf(
            "__lib" to "forum_favor2",
            "__act" to "forum_favor",
            "action" to if (add) "add" else "del",
            "__output" to "8",
            "raw" to "3"
        )
        if (stid != 0) {
            fields["stid"] = stid.toString()
        } else {
            fields["fid"] = fid.toString()
        }
        val raw = http.postFormFieldsGbk("${http.baseDomain()}/nuke.php", fields)
        raw.contains("操作成功") || !raw.contains("error")
    }

    suspend fun fetchUserProfile(uid: String): Result<UserProfile> = runCatching {
        val query = "uid=$uid"
        val url = "${http.baseDomain()}/nuke.php?__lib=ucp&__act=get&__output=8&$query"
        val raw = http.getGbk(
            url,
            extraHeaders = mapOf("Referer" to "${http.baseDomain()}/nuke.php?func=ucp&$query")
        )
        val root = parseObject(raw)
        val dataObj = root.obj("data")?.obj("0") ?: root.obj("data") ?: throw IllegalStateException(extractErrorMessage(root))
        val moneyRaw = dataObj.long("money")
        val yz = dataObj.str("yz")
        val muteTime = dataObj.long("mute_time")
        val nowSec = System.currentTimeMillis() / 1000L
        UserProfile(
            uid = dataObj.str("uid").ifBlank { uid },
            username = dataObj.str("username"),
            avatarUrl = NgaJsonCleaner.parseAvatarUrl(dataObj.str("avatar")),
            group = dataObj.str("group"),
            fame = dataObj.str("fame").ifBlank {
                val r = dataObj.str("rvrc").toFloatOrNull()
                if (r != null) (r / 10f).toString().removeSuffix(".0") else "0"
            },
            postCount = dataObj.str("posts").ifBlank { dataObj.str("postnum").ifBlank { "0" } },
            money = moneyRaw.toString(),
            moneyText = formatCopperMoney(moneyRaw),
            registerDate = formatUnixDate(dataObj.long("regdate")),
            lastVisitDate = dataObj.long("lastvisit").takeIf { it > 0 }?.let { NgaJsonCleaner.formatRelativeTime(it) }.orEmpty(),
            ipLocation = dataObj.str("ipLoc").ifBlank { dataObj.str("ip_loc").ifBlank { dataObj.str("loc") } }.trim(),
            honor = cleanHonor(dataObj.str("honor").ifBlank { dataObj.str("title") }),
            followCount = dataObj.int("follow_num"),
            followerCount = dataObj.int("follow_by_num"),
            signature = NgaJsonCleaner.unescapeHtmlEntities(dataObj.str("sign").ifBlank { dataObj.str("signature") }),
            isMuted = muteTime > nowSec,
            isNuked = yz == "-1" || yz == "-2"
        )
    }

    private fun parseClientDevice(raw: String): Pair<String, String> {
        if (raw.isBlank()) return "web" to "PC网页"
        val trimmed = raw.trim()
        val spaceIdx = trimmed.indexOf(' ')
        val code = if (spaceIdx > 0) trimmed.substring(0, spaceIdx).trim() else trimmed
        val rest = if (spaceIdx > 0) trimmed.substring(spaceIdx + 1).trim() else ""
        val lower = trimmed.lowercase()

        val platform = when {
            code in setOf("1", "7", "101") || lower.contains("ios") || lower.contains("iphone") || lower.contains("ipad") -> "ios"
            code in setOf("8", "100") || lower.contains("android") -> "android"
            code in setOf("9", "103") || lower.contains("windows") -> "wp"
            else -> "other"
        }

        val cleanDetail = rest
            .replace(Regex("^(Android|iOS|iPhone|iPad)\\s*[:/\\-]?\\s*", RegexOption.IGNORE_CASE), "")
            .trim()

        val label = when (platform) {
            "android" -> when {
                rest.isBlank() || rest.equals("android", ignoreCase = true) -> "Android"
                cleanDetail.isNotBlank() && !cleanDetail.equals("android", ignoreCase = true) -> "Android · $cleanDetail"
                else -> "Android"
            }
            "ios" -> when {
                rest.isBlank() || rest.equals("ios", ignoreCase = true) -> "iOS"
                rest.contains("iPhone", ignoreCase = true) || rest.contains("iPad", ignoreCase = true) -> rest
                cleanDetail.isNotBlank() -> "iOS · $cleanDetail"
                else -> "iOS"
            }
            "wp" -> if (rest.isNotBlank()) "Windows · $rest" else "Windows"
            else -> if (rest.isNotBlank()) rest else trimmed
        }
        return platform to label
    }

    private fun formatUnixDate(sec: Long): String {
        if (sec <= 0L) return ""
        return runCatching {
            SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(sec * 1000L))
        }.getOrDefault("")
    }

    private fun formatCopperMoney(copper: Long): String {
        if (copper <= 0L) return ""
        val gold = copper / 10000L
        val silver = (copper % 10000L) / 100L
        val c = copper % 100L
        return buildString {
            if (gold > 0) append("${gold}金")
            if (silver > 0) append("${silver}银")
            if (c > 0 || isEmpty()) append("${c}铜")
        }
    }

    private fun cleanHonor(raw: String): String {
        val unescaped = NgaJsonCleaner.unescapeHtmlEntities(raw).trim()
        if (unescaped.isBlank()) return ""
        // NGA honor field often starts with a leading space + expiry timestamp (e.g. " 1799999999 称号")
        return unescaped.replace(Regex("^\\d{6,12}\\s+"), "").trim()
    }

    private fun resolveMedals(rawIds: String, medalsObj: JSONObject?): List<String> {
        if (rawIds.isBlank() || medalsObj == null) return emptyList()
        return rawIds.split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapNotNull { id ->
                val entry = medalsObj.obj(id) ?: return@mapNotNull null
                NgaJsonCleaner.unescapeHtmlEntities(entry.str("1").ifBlank { entry.str("2") }).takeIf { it.isNotBlank() }
            }
            .distinct()
            .take(6)
    }

    private fun extractErrorMessage(root: JSONObject): String {
        val errMsg = root.obj("error")?.str("0")
        if (!errMsg.isNullOrBlank()) return NgaJsonCleaner.unescapeHtmlEntities(errMsg)
        val dataMsg = root.obj("data")?.obj("__MESSAGE")
        if (dataMsg != null) {
            val m = dataMsg.str("1").ifBlank { dataMsg.str("0") }
            if (m.isNotBlank()) return NgaJsonCleaner.unescapeHtmlEntities(m)
        }
        return "加载失败，请检查网络连接或重新登录 NGA"
    }

    private fun JSONObject.obj(key: String): JSONObject? = runCatching { getJSONObject(key) }.getOrNull()
    private fun JSONObject.arr(key: String): JSONArray? = runCatching { getJSONArray(key) }.getOrNull()
    private fun JSONObject.str(key: String): String = getString(key) ?: ""
    private fun JSONObject.int(key: String): Int = runCatching { getIntValue(key) }.getOrElse { str(key).toIntOrNull() ?: 0 }
    private fun JSONObject.long(key: String): Long = runCatching { getLongValue(key) }.getOrElse { str(key).toLongOrNull() ?: 0L }
}
