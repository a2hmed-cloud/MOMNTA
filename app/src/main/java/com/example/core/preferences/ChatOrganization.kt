package com.example.core.preferences

import com.example.data.repository.SocialRepository
import com.example.domain.model.Conversation
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local-only chat organization models stored inside DataStore.
 * Guarantees ZERO Firestore reads/writes for categories and contact nicknames.
 */
data class ChatCategory(
    val id: String,
    val label: String
)

data class ChatOrganizationState(
    val categories: List<ChatCategory> = emptyList(),
    val conversationCategories: Map<String, String> = emptyMap(),
    val nicknames: Map<String, String> = emptyMap()
) {
    fun categoryFor(conversationId: String): String? =
        conversationCategories[conversationId]?.takeIf { id ->
            id.isNotBlank() && categories.any { it.id == id }
        }

    fun nicknameKeyFor(conversation: Conversation, currentUserId: String): String {
        if (conversation.isGroupConversation) return conversation.id
        val peerUid = conversation.memberUids.firstOrNull { it != currentUserId && it.isNotBlank() }
        return peerUid ?: conversation.id
    }

    fun customNicknameFor(conversation: Conversation, currentUserId: String): String? {
        val key = nicknameKeyFor(conversation, currentUserId)
        return nicknames[key]?.trim()?.takeIf { it.isNotBlank() }
    }

    fun customNicknameForKey(key: String): String? =
        nicknames[key]?.trim()?.takeIf { it.isNotBlank() }

    fun resolveDisplayTitle(conversation: Conversation, currentUserId: String): String {
        return customNicknameFor(conversation, currentUserId)
            ?: SocialRepository.resolveConversationTitle(conversation, currentUserId)
    }

    fun toJsonString(): String {
        val root = JSONObject()
        val catsArr = JSONArray()
        categories.take(MAX_CATEGORIES).forEach { cat ->
            val obj = JSONObject()
            obj.put("id", cat.id)
            obj.put("label", cat.label)
            catsArr.put(obj)
        }
        root.put("categories", catsArr)

        val assignObj = JSONObject()
        conversationCategories.forEach { (convId, catId) ->
            if (convId.isNotBlank() && catId.isNotBlank()) {
                assignObj.put(convId, catId)
            }
        }
        root.put("assignments", assignObj)

        val nickObj = JSONObject()
        nicknames.forEach { (key, alias) ->
            if (key.isNotBlank() && alias.isNotBlank()) {
                nickObj.put(key, alias)
            }
        }
        root.put("nicknames", nickObj)
        return root.toString()
    }

    companion object {
        const val MAX_CATEGORIES = 12
        const val MAX_CATEGORY_LABEL_LEN = 24
        const val MAX_NICKNAME_LEN = 40

        fun fromJsonString(raw: String?): ChatOrganizationState {
            if (raw.isNullOrBlank()) return ChatOrganizationState()
            return try {
                val root = JSONObject(raw)
                val cats = mutableListOf<ChatCategory>()
                val catsArr = root.optJSONArray("categories")
                if (catsArr != null) {
                    for (i in 0 until minOf(catsArr.length(), MAX_CATEGORIES)) {
                        val obj = catsArr.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val label = obj.optString("label").trim().take(MAX_CATEGORY_LABEL_LEN)
                        if (id.isNotBlank() && label.isNotBlank() && cats.none { it.id == id }) {
                            cats.add(ChatCategory(id = id, label = label))
                        }
                    }
                }
                val validCatIds = cats.map { it.id }.toSet()

                val assignments = mutableMapOf<String, String>()
                val assignObj = root.optJSONObject("assignments")
                if (assignObj != null) {
                    val keys = assignObj.keys()
                    while (keys.hasNext()) {
                        val convId = keys.next()
                        val catId = assignObj.optString(convId).trim()
                        if (convId.isNotBlank() && catId in validCatIds) {
                            assignments[convId] = catId
                        }
                    }
                }

                val nicks = mutableMapOf<String, String>()
                val nickObj = root.optJSONObject("nicknames")
                if (nickObj != null) {
                    val keys = nickObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val alias = nickObj.optString(key).trim().take(MAX_NICKNAME_LEN)
                        if (key.isNotBlank() && alias.isNotBlank()) {
                            nicks[key] = alias
                        }
                    }
                }

                ChatOrganizationState(
                    categories = cats,
                    conversationCategories = assignments,
                    nicknames = nicks
                )
            } catch (_: Exception) {
                ChatOrganizationState()
            }
        }
    }
}

/**
 * Ephemeral in-memory preview for the outside chat list.
 * Keyed by (conversationId, updatedAtMs) so it never stores decrypted message bodies on disk.
 */
data class ResolvedChatPreview(
    val conversationId: String,
    val messageId: String,
    val updatedAtMs: Long,
    val senderId: String,
    val senderName: String,
    val isFromMe: Boolean,
    val messageType: String,
    val mediaKind: String,
    val sharedMomentTitle: String,
    val text: String,
    val decryptFailed: Boolean = false
) {
    val isImage: Boolean get() = mediaKind == "IMAGE" || messageType == "IMAGE"
    val isAudio: Boolean get() = mediaKind == "AUDIO" || messageType == "AUDIO"
    val isSharedMoment: Boolean get() = messageType == "MOMENT_SHARE" || sharedMomentTitle.isNotBlank()
}

/**
 * Deterministic sorting helper for the chat inbox: most recently updated/sent conversation first.
 */
fun sortConversationsByRecent(conversations: List<Conversation>): List<Conversation> =
    conversations.sortedWith(
        compareByDescending<Conversation> { it.updatedAt?.toDate()?.time ?: 0L }
            .thenByDescending { it.createdAt?.toDate()?.time ?: 0L }
    )
