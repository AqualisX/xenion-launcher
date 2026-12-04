package com.xenoorigin.xenion.account

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AccountType { MICROSOFT, OFFLINE }

/** บัญชีผู้เล่น; sealedRefresh = refresh token ของ Microsoft ที่เข้ารหัสด้วย Android Keystore แล้ว (ไม่เก็บแบบอ่านได้) */
data class Account(val uuid: String, val name: String, val type: AccountType, val skinUrl: String? = null, val sealedRefresh: String? = null) {
    companion object {
        /** UUID มาตรฐานของโหมดออฟไลน์ (เหมือนที่เซิร์ฟเวอร์ offline-mode คำนวณ) */
        fun offline(name: String) =
            Account(UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray()).toString().replace("-", ""), name, AccountType.OFFLINE)

        private val TEXTURE = Regex("""^https://textures\.minecraft\.net/texture/([0-9a-f]{40,64})$""")
        fun skinHash(url: String?): String? = url?.let { TEXTURE.find(it)?.groupValues?.get(1) }
    }
}

data class AccountList(val accounts: List<Account>, val active: String?) {
    val activeAccount: Account? get() = accounts.firstOrNull { it.uuid == active } ?: accounts.firstOrNull()

    fun add(a: Account) = AccountList(accounts.filterNot { it.uuid == a.uuid } + a, a.uuid)
    fun remove(uuid: String): AccountList {
        val rest = accounts.filterNot { it.uuid == uuid }
        return AccountList(rest, if (active == uuid) rest.firstOrNull()?.uuid else active)
    }
    fun select(uuid: String) = if (accounts.any { it.uuid == uuid }) copy(active = uuid) else this

    fun toJson(): String = JSONObject().apply {
        put("active", active ?: JSONObject.NULL)
        put("accounts", JSONArray().apply {
            accounts.forEach { a ->
                put(JSONObject().put("uuid", a.uuid).put("name", a.name).put("type", a.type.name)
                    .put("skin", a.skinUrl ?: JSONObject.NULL).put("refresh", a.sealedRefresh ?: JSONObject.NULL))
            }
        })
    }.toString()

    companion object {
        fun fromJson(text: String): AccountList = runCatching {
            val o = JSONObject(text)
            val arr = o.getJSONArray("accounts")
            fun JSONObject.str(k: String) = if (isNull(k)) null else optString(k)
            val list = (0 until arr.length()).map { arr.getJSONObject(it) }.map {
                Account(it.getString("uuid"), it.getString("name"), AccountType.valueOf(it.getString("type")), it.str("skin"), it.str("refresh"))
            }
            AccountList(list, o.str("active"))
        }.getOrDefault(AccountList(emptyList(), null))
    }
}

object OfflineName {
    private val OK = Regex("""^[A-Za-z0-9_]{3,16}$""")
    fun valid(n: String) = OK.matches(n)
    fun problem(n: String): String? = if (valid(n)) null else "Use 3–16 letters, numbers or _"
}

/** คำตอบ "OK:device_code\tuser_code\turi\tinterval\texpires" จาก Rust core */
data class DeviceLogin(val deviceCode: String, val userCode: String, val uri: String, val intervalSecs: Int, val expiresSecs: Int) {
    companion object {
        fun parse(s: String): DeviceLogin? {
            if (!s.startsWith("OK:")) return null
            val p = s.removePrefix("OK:").split('\t')
            if (p.size != 5) return null
            return DeviceLogin(p[0], p[1], p[2], p[3].toIntOrNull() ?: 5, p[4].toIntOrNull() ?: 900)
        }
    }
}
