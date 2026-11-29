package com.echocraft.launcher.domain

import android.content.Context
import com.echocraft.launcher.core.McJson
import com.echocraft.launcher.core.offlineUuid
import com.echocraft.launcher.domain.model.Account
import com.echocraft.launcher.domain.model.AccountStore
import com.echocraft.launcher.domain.model.AccountType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 账户仓库。当前完整支持离线账户（用户名 + 离线 UUID，与原版离线登录算法一致），
 * 微软账户预留了 token 字段与登录入口位置，后续接入 OAuth 设备码流程即可。
 */
class AccountRepository(context: Context) {

    private val prefs = context.getSharedPreferences("echo_accounts", Context.MODE_PRIVATE)
    private val _store = MutableStateFlow(load())
    val store: StateFlow<AccountStore> = _store.asStateFlow()

    val selected: Account? get() = _store.value.selected

    fun addOffline(username: String): Result<Account> {
        val name = username.trim()
        if (name.length < 3 || name.length > 16) {
            return Result.failure(IllegalArgumentException("用户名长度需为 3~16 个字符"))
        }
        if (!name.matches(Regex("^[A-Za-z0-9_]+$"))) {
            return Result.failure(IllegalArgumentException("只能使用字母、数字和下划线"))
        }
        if (_store.value.accounts.any { it.username.equals(name, ignoreCase = true) }) {
            return Result.failure(IllegalArgumentException("该用户名已存在"))
        }
        val account = Account(username = name, uuid = offlineUuid(name), type = AccountType.OFFLINE)
        save(_store.value.copy(accounts = _store.value.accounts + account, selectedUuid = account.uuid))
        return Result.success(account)
    }

    fun select(uuid: String) {
        save(_store.value.copy(selectedUuid = uuid))
    }

    fun remove(uuid: String) {
        val remaining = _store.value.accounts.filterNot { it.uuid == uuid }
        val nextSelected = _store.value.selectedUuid?.takeIf { id -> remaining.any { it.uuid == id } }
            ?: remaining.firstOrNull()?.uuid
        save(AccountStore(remaining, nextSelected))
    }

    /** 供后续微软登录流程写入 token 后调用。 */
    fun upsert(account: Account) {
        val list = _store.value.accounts.toMutableList()
        val index = list.indexOfFirst { it.uuid == account.uuid }
        if (index >= 0) list[index] = account else list += account
        save(_store.value.copy(accounts = list, selectedUuid = account.uuid))
    }

    private fun save(store: AccountStore) {
        _store.value = store
        prefs.edit().putString(KEY, McJson.encodeToString(AccountStore.serializer(), store)).apply()
    }

    private fun load(): AccountStore {
        val text = prefs.getString(KEY, null) ?: return AccountStore()
        return runCatching { McJson.decodeFromString(AccountStore.serializer(), text) }
            .getOrElse { AccountStore() }
    }

    private companion object {
        const val KEY = "accounts_json"
    }
}
