package com.palmnote.domain.util

import com.palmnote.data.db.entity.Wallet
import org.junit.Assert.assertEquals
import org.junit.Test

class WalletGroupsTest {

    private fun wallet(
        id: Long,
        name: String,
        group: String = "",
        createdAt: Long = id,
        isDefault: Boolean = false
    ) = Wallet(
        id = id,
        name = name,
        type = Wallet.TYPE_E_WALLET,
        groupName = group,
        createdAt = createdAt,
        isDefault = isDefault
    )

    @Test
    fun `空串落入默认组且预置组排在自定义组之前`() {
        val wallets = listOf(
            wallet(1, "默认一"),
            wallet(2, "自建早", group = "旅行", createdAt = 100),
            wallet(3, "投资", group = WalletGroups.INVESTMENT, createdAt = 300),
            wallet(4, "自建晚", group = "家庭", createdAt = 200),
            wallet(5, "储蓄", group = WalletGroups.SAVINGS, createdAt = 400),
            wallet(6, "默认二")
        )
        val groups = WalletGroups.derive(wallets)
        assertEquals(
            listOf(WalletGroups.DEFAULT, WalletGroups.SAVINGS, WalletGroups.INVESTMENT, "旅行", "家庭"),
            groups.map { it.name }
        )
        assertEquals(listOf("默认一", "默认二"), groups.first().wallets.map { it.name })
    }

    @Test
    fun `空组隐藏且组内保持输入顺序`() {
        val wallets = listOf(
            wallet(2, "B 账户", group = "储蓄", createdAt = 1),
            wallet(1, "A 账户", group = "储蓄", createdAt = 2)
        )
        val groups = WalletGroups.derive(wallets)
        assertEquals(1, groups.size)
        assertEquals(listOf("B 账户", "A 账户"), groups.single().wallets.map { it.name })
    }

    @Test
    fun `分组名两侧空白归一化且无账户时为空列表`() {
        val groups = WalletGroups.derive(listOf(wallet(1, "带空格", group = "  自定义  ")))
        assertEquals("自定义", groups.single().name)
        assertEquals(emptyList<WalletGroups.Group>(), WalletGroups.derive(emptyList()))
    }
}
