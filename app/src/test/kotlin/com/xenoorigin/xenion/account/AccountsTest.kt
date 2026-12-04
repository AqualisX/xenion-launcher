package com.xenoorigin.xenion.account

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccountsTest {
    @Test fun offlineNamesFollowMinecraftRules() {
        assertTrue(OfflineName.valid("Steve_123"))
        assertFalse(OfflineName.valid("ab"))                 // สั้นเกิน
        assertFalse(OfflineName.valid("a".repeat(17)))       // ยาวเกิน
        assertFalse(OfflineName.valid("สตีฟ"))
        assertFalse(OfflineName.valid("bad name"))
        assertEquals("Use 3–16 letters, numbers or _", OfflineName.problem("x!"))
        assertNull(OfflineName.problem("Alex"))
    }

    @Test fun offlineUuidIsTheStandardOfflinePlayerUuid() {
        val u = Account.offline("Alex").uuid
        assertEquals(java.util.UUID.nameUUIDFromBytes("OfflinePlayer:Alex".toByteArray()).toString().replace("-", ""), u)
        assertEquals('3', u[12]) // UUID รุ่น 3
    }

    @Test fun accountsRoundTripThroughJson() {
        val list = AccountList(
            listOf(Account.offline("Alex"), Account("0123456789abcdef0123456789abcdef", "Steve123", AccountType.MICROSOFT, "https://textures.minecraft.net/texture/abc", "SEALED")),
            active = "0123456789abcdef0123456789abcdef",
        )
        val back = AccountList.fromJson(list.toJson())
        assertEquals(list, back)
        assertEquals("Steve123", back.activeAccount?.name)
    }

    @Test fun brokenFileGivesEmptyList() {
        assertTrue(AccountList.fromJson("not json").accounts.isEmpty())
    }

    @Test fun removingTheActiveAccountPicksAnother() {
        val a = Account.offline("Alex"); val b = Account.offline("Bob")
        val l = AccountList(listOf(a, b), a.uuid).remove(a.uuid)
        assertEquals(b.uuid, l.active)
        assertEquals(listOf(b), l.accounts)
    }

    @Test fun addingTheSameAccountReplacesItAndMakesItActive() {
        val a = Account.offline("Alex")
        val l = AccountList(listOf(a, Account.offline("Bob")), null).add(a.copy(skinUrl = "s"))
        assertEquals(2, l.accounts.size)
        assertEquals(a.uuid, l.active)
        assertEquals("s", l.accounts.first { it.uuid == a.uuid }.skinUrl)
    }

    @Test fun parsesDeviceCodeAnswerFromCore() {
        val d = DeviceLogin.parse("OK:DC\tABCD-EFGH\thttps://www.microsoft.com/link\t5\t900")!!
        assertEquals("ABCD-EFGH", d.userCode)
        assertEquals(5, d.intervalSecs)
        assertNull(DeviceLogin.parse("ERR:nope"))
    }

    @Test fun skinHashComesFromTextureUrlOnly() {
        assertEquals("ab12".repeat(16), Account.skinHash("https://textures.minecraft.net/texture/" + "ab12".repeat(16)))
        assertNull(Account.skinHash("https://evil.example/texture/" + "ab12".repeat(16)))
        assertNull(Account.skinHash(null))
    }
}
