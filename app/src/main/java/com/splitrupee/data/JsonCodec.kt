package com.splitrupee.data

import com.splitrupee.domain.Expense
import com.splitrupee.domain.Group
import com.splitrupee.domain.Member
import com.splitrupee.domain.Settlement
import com.splitrupee.domain.SplitType
import org.json.JSONArray
import org.json.JSONObject

/** Plain JSON (Android's built-in org.json), used for the save file and for sharing a group. */
object JsonCodec {
    private const val FORMAT = "splitrupee"
    private const val VERSION = 1

    fun encodeAll(groups: List<Group>): String = JSONObject()
        .put("app", FORMAT)
        .put("v", VERSION)
        .put("groups", JSONArray().apply { groups.forEach { put(group(it)) } })
        .toString()

    fun decodeAll(text: String): List<Group> {
        val root = JSONObject(text)
        val arr = root.getJSONArray("groups")
        return (0 until arr.length()).map { group(arr.getJSONObject(it)) }
    }

    private const val SHARE_PREFIX = "SPLITRUPEE:"
    private val shareToken = Regex("SPLITRUPEE:([A-Za-z0-9_-]+)")

    fun encodeGroup(g: Group): String = JSONObject()
        .put("app", FORMAT)
        .put("v", VERSION)
        .put("group", group(g))
        .toString()

    /** Short one-line code for sharing: SPLITRUPEE:<compressed group>. Safe to paste in any chat. */
    fun encodeShareCode(g: Group): String {
        val bytes = java.io.ByteArrayOutputStream().also { out ->
            java.util.zip.GZIPOutputStream(out).use { it.write(encodeGroup(g).toByteArray(Charsets.UTF_8)) }
        }.toByteArray()
        return SHARE_PREFIX + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    /**
     * Finds a shared group anywhere in a pasted message: either the short SPLITRUPEE: code or
     * the older plain-JSON format. Returns null if there isn't one.
     */
    fun decodeSharedGroup(text: String): Group? {
        shareToken.find(text)?.let { m ->
            try {
                val bytes = java.util.Base64.getUrlDecoder().decode(m.groupValues[1])
                val json = java.util.zip.GZIPInputStream(bytes.inputStream()).use { it.readBytes() }
                    .toString(Charsets.UTF_8)
                val root = JSONObject(json)
                if (root.optString("app") == FORMAT) return group(root.getJSONObject("group"))
            } catch (e: Exception) {
                // fall through to the older format
            }
        }
        return try {
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) null else {
                val root = JSONObject(text.substring(start, end + 1))
                if (root.optString("app") != FORMAT) null else group(root.getJSONObject("group"))
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun group(g: Group) = JSONObject()
        .put("id", g.id)
        .put("name", g.name)
        .put("updatedAt", g.updatedAt)
        .put("members", JSONArray().apply { g.members.forEach { put(member(it)) } })
        .put("expenses", JSONArray().apply { g.expenses.forEach { put(expense(it)) } })
        .put("settlements", JSONArray().apply { g.settlements.forEach { put(settlement(it)) } })

    private fun group(o: JSONObject) = Group(
        id = o.getString("id"),
        name = o.getString("name"),
        updatedAt = o.optLong("updatedAt"),
        members = o.getJSONArray("members").objects().map(::member),
        expenses = o.getJSONArray("expenses").objects().map(::expense),
        settlements = o.getJSONArray("settlements").objects().map(::settlement),
    )

    private fun member(m: Member) = JSONObject()
        .put("id", m.id).put("name", m.name).put("updatedAt", m.updatedAt).put("deleted", m.deleted)

    private fun member(o: JSONObject) = Member(
        id = o.getString("id"),
        name = o.getString("name"),
        updatedAt = o.optLong("updatedAt"),
        deleted = o.optBoolean("deleted"),
    )

    private fun expense(e: Expense) = JSONObject()
        .put("id", e.id)
        .put("description", e.description)
        .put("amountPaise", e.amountPaise)
        .put("paidBy", e.paidBy)
        .put("splitType", e.splitType.name)
        .put("shares", JSONObject().apply { e.shares.forEach { (k, v) -> put(k, v) } })
        .put("createdAt", e.createdAt)
        .put("updatedAt", e.updatedAt)
        .put("deleted", e.deleted)

    private fun expense(o: JSONObject): Expense {
        val sharesObj = o.getJSONObject("shares")
        val shares = sharesObj.keys().asSequence().associateWith { sharesObj.getLong(it) }
        return Expense(
            id = o.getString("id"),
            description = o.getString("description"),
            amountPaise = o.getLong("amountPaise"),
            paidBy = o.getString("paidBy"),
            splitType = runCatching { SplitType.valueOf(o.getString("splitType")) }.getOrDefault(SplitType.EXACT),
            shares = shares,
            createdAt = o.optLong("createdAt"),
            updatedAt = o.optLong("updatedAt"),
            deleted = o.optBoolean("deleted"),
        )
    }

    private fun settlement(s: Settlement) = JSONObject()
        .put("id", s.id)
        .put("fromId", s.fromId)
        .put("toId", s.toId)
        .put("amountPaise", s.amountPaise)
        .put("createdAt", s.createdAt)
        .put("updatedAt", s.updatedAt)
        .put("deleted", s.deleted)

    private fun settlement(o: JSONObject) = Settlement(
        id = o.getString("id"),
        fromId = o.getString("fromId"),
        toId = o.getString("toId"),
        amountPaise = o.getLong("amountPaise"),
        createdAt = o.optLong("createdAt"),
        updatedAt = o.optLong("updatedAt"),
        deleted = o.optBoolean("deleted"),
    )

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map { getJSONObject(it) }
}
