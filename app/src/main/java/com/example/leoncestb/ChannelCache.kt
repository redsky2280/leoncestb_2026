package com.example.leoncestb

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Keeps the last channels of each portal on the device, so Live TV shows them at once next time. */
object ChannelCache {

    // Kept in the app's data folder, not the cache, so Clear cache does not remove it.
    // Only Clear data or uninstalling the app removes saved channel and category lists.
    private fun file(context: Context, portalId: String) = File(context.filesDir, "live_$portalId.json")

    fun write(context: Context, portalId: String, categories: List<PortalCategory>, channels: List<PortalChannel>) {
        try {
            val root = JSONObject()
            root.put("categories", JSONArray().apply {
                categories.forEach { put(JSONObject().put("id", it.id).put("title", it.title)) }
            })
            root.put("channels", JSONArray().apply {
                channels.forEach {
                    put(
                        JSONObject()
                            .put("id", it.id)
                            .put("name", it.name)
                            .put("number", it.number)
                            .put("logo", it.logo)
                            .put("command", it.command)
                            .put("categoryId", it.categoryId)
                            .put("catchupDays", it.catchupDays)
                            .put("catchupTemplate", it.catchupTemplate)
                    )
                }
            })
            file(context, portalId).writeText(root.toString())
        } catch (e: Exception) {
            // Saving is only a speed-up; ignore failures.
        }
    }

    fun read(context: Context, portalId: String): Pair<List<PortalCategory>, List<PortalChannel>>? {
        val f = file(context, portalId)
        if (!f.exists()) return null
        return try {
            val root = JSONObject(f.readText())
            val catArr = root.getJSONArray("categories")
            val chanArr = root.getJSONArray("channels")
            val cats = (0 until catArr.length()).map { i ->
                val o = catArr.getJSONObject(i)
                PortalCategory(o.getString("id"), o.getString("title"))
            }
            val chans = (0 until chanArr.length()).map { i ->
                val o = chanArr.getJSONObject(i)
                PortalChannel(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    number = o.optString("number"),
                    logo = o.optString("logo"),
                    command = o.getString("command"),
                    categoryId = o.optString("categoryId"),
                    catchupDays = o.optInt("catchupDays", 0),
                    catchupTemplate = o.optString("catchupTemplate")
                )
            }
            cats to chans
        } catch (e: Exception) {
            null
        }
    }
}
