package com.example.leoncestb

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class PortalStorage(context: Context) {

    private val preferences = context.getSharedPreferences(
        "leonce_portal_accounts",
        Context.MODE_PRIVATE
    )

    fun savePortal(account: PortalAccount): Boolean {
        val accounts = getPortals().toMutableList()
        val index = accounts.indexOfFirst { it.id == account.id }

        // An update keeps its place; a new account goes to the far right of Home.
        if (index >= 0) accounts[index] = account else accounts.add(account)

        return writeAll(accounts)
    }

    /** The account's place on Home, counted from the left, after the Add card. 0 is the first card. */
    fun positionOf(id: String): Int {
        val accounts = getPortals()
        val index = accounts.indexOfFirst { it.id == id }
        return if (index < 0) 0 else accounts.size - 1 - index
    }

    /** Moves an account to a place on Home, counted from the left after the Add card. 0 is the first card. */
    fun moveAccount(id: String, position: Int): Boolean {
        val accounts = getPortals().toMutableList()
        val current = accounts.indexOfFirst { it.id == id }
        if (current < 0) return false
        val item = accounts.removeAt(current)
        val target = (accounts.size - position).coerceIn(0, accounts.size)
        accounts.add(target, item)
        return writeAll(accounts)
    }

    fun getPortals(): List<PortalAccount> {
        val savedData = preferences.getString("portals", null)
            ?: return emptyList()

        return try {
            val jsonArray = JSONArray(savedData)

            (0 until jsonArray.length()).map { index ->
                fromJson(jsonArray.getJSONObject(index))
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun deletePortal(id: String): Boolean {
        val accounts = getPortals()
        val removed = accounts.firstOrNull { it.id == id }

        // Remove the copy of an attached playlist, if there is one.
        removed?.playlistFile?.takeIf { it.isNotBlank() }?.let { File(it).delete() }

        return writeAll(accounts.filterNot { it.id == id })
    }

    private fun writeAll(accounts: List<PortalAccount>): Boolean {
        val jsonArray = JSONArray()
        accounts.forEach { jsonArray.put(toJson(it)) }

        return preferences.edit()
            .putString("portals", jsonArray.toString())
            .commit()
    }

    private fun toJson(portal: PortalAccount): JSONObject =
        JSONObject().apply {
            put("id", portal.id)
            put("name", portal.name)
            put("portalUrl", portal.portalUrl)
            put("macAddress", portal.macAddress)
            put("isActive", portal.isActive)
            put("type", portal.type)
            put("username", portal.username)
            put("password", SecureStore.encrypt(portal.password))
            put("playlistUrl", portal.playlistUrl)
            put("playlistFile", portal.playlistFile)
            put("expiresAt", portal.expiresAt)
        }

    private fun fromJson(json: JSONObject): PortalAccount =
        PortalAccount(
            id = json.getString("id"),
            name = json.getString("name"),
            portalUrl = json.optString("portalUrl"),
            macAddress = json.optString("macAddress"),
            isActive = json.optBoolean("isActive", false),
            type = json.optString("type", AccountType.STALKER),
            username = json.optString("username"),
            password = runCatching { SecureStore.decrypt(json.optString("password")) }.getOrDefault(""),
            playlistUrl = json.optString("playlistUrl"),
            playlistFile = json.optString("playlistFile"),
            expiresAt = json.optLong("expiresAt", 0L)
        )
}
