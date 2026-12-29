package com.example.thoitiet

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

data class SavedPlace(val name: String, val lat: Double, val lon: Double)

/** Cac dia diem nguoi dung luu them ngoai vi tri hien tai. */
class PlaceStore(context: Context) {
    private val prefs = context.getSharedPreferences("places", Context.MODE_PRIVATE)

    fun all(): List<SavedPlace> {
        val array = JSONArray(prefs.getString("list", "[]"))
        return (0 until array.length()).map {
            val item = array.getJSONObject(it)
            SavedPlace(item.getString("name"), item.getDouble("lat"), item.getDouble("lon"))
        }
    }

    fun add(place: SavedPlace) = save(all().filter { it.name != place.name } + place)

    fun remove(place: SavedPlace) = save(all() - place)

    private fun save(places: List<SavedPlace>) {
        val array = JSONArray()
        places.forEach {
            array.put(JSONObject().put("name", it.name).put("lat", it.lat).put("lon", it.lon))
        }
        prefs.edit { putString("list", array.toString()) }
    }
}
