package com.zhuang.ngapro.core.network

data class PassportCredentials(
    val uid: String = "",
    val cid: String = ""
) {
    val isValid: Boolean
        get() = uid.isNotBlank() && cid.isNotBlank()
}

/**
 * Extracts valid NGA passport cookies from raw CookieManager strings.
 *
 * NGA may set guest / placeholder values on parent domains; real NGA UIDs are strictly numeric.
 */
object PassportCookieParser {

    fun parse(vararg rawCookieStrings: String?): PassportCredentials {
        val uids = LinkedHashSet<String>()
        val cids = LinkedHashSet<String>()

        rawCookieStrings.filterNotNull().forEach { raw ->
            raw.split(";").forEach { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) return@forEach
                val key = part.substring(0, idx).trim()
                val value = part.substring(idx + 1).trim()
                if (value.isBlank()) return@forEach
                when (key) {
                    "ngaPassportUid" -> {
                        if (isValidUid(value)) uids.add(value)
                    }
                    "ngaPassportCid" -> {
                        if (value.length >= 6 && !value.equals("deleted", ignoreCase = true)) {
                            cids.add(value)
                        }
                    }
                }
            }
        }

        val uid = uids.lastOrNull().orEmpty()
        val cid = cids.lastOrNull().orEmpty()
        return if (uid.isNotBlank() && cid.isNotBlank()) {
            PassportCredentials(uid = uid, cid = cid)
        } else {
            PassportCredentials()
        }
    }

    fun isValidUid(value: String): Boolean =
        value.length in 1..20 && value.all { it in '0'..'9' } && value != "0"
}
