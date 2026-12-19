package org.wireka

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

class Store(context: Context) : SQLiteOpenHelper(context, "wireka.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE observations(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, identity TEXT NOT NULL, name TEXT NOT NULL, lat REAL NOT NULL, lon REAL NOT NULL, accuracy REAL NOT NULL, rssi INTEGER NOT NULL, time INTEGER NOT NULL, UNIQUE(kind,identity,lat,lon,time))")
        db.execSQL("CREATE INDEX obs_identity ON observations(kind,identity)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun add(kind:String, identity:String, name:String, lat:Double, lon:Double, accuracy:Float, rssi:Int, time:Long) {
        val v=android.content.ContentValues().apply { put("kind",kind); put("identity",identity); put("name",name); put("lat",lat); put("lon",lon); put("accuracy",accuracy.toDouble()); put("rssi",rssi); put("time",time) }
        writableDatabase.insertWithOnConflict("observations",null,v,SQLiteDatabase.CONFLICT_IGNORE)
    }
    fun all(query:String=""): List<JSONObject> {
        val rows=mutableListOf<JSONObject>(); val c=readableDatabase.rawQuery("SELECT kind,identity,name,lat,lon,accuracy,rssi,time FROM observations WHERE name LIKE ? OR identity LIKE ? ORDER BY time DESC LIMIT 4000", arrayOf("%$query%","%$query%"))
        c.use { while(it.moveToNext()) rows += JSONObject().put("kind",it.getString(0)).put("identity",it.getString(1)).put("name",it.getString(2)).put("lat",it.getDouble(3)).put("lon",it.getDouble(4)).put("accuracy",it.getDouble(5)).put("rssi",it.getInt(6)).put("time",it.getLong(7)) }; return rows
    }
    fun import(data: JSONArray): Int { var count=0; val db=writableDatabase; db.beginTransaction(); try { for(i in 0 until data.length()) { val o=data.optJSONObject(i)?:continue; if(!o.has("identity")||!o.has("lat")||!o.has("lon")) continue
        val v=android.content.ContentValues().apply { put("kind",o.optString("kind","wifi"));put("identity",o.optString("identity"));put("name",o.optString("name","Unknown"));put("lat",o.optDouble("lat"));put("lon",o.optDouble("lon"));put("accuracy",o.optDouble("accuracy",50.0));put("rssi",o.optInt("rssi"));put("time",o.optLong("time",System.currentTimeMillis())) }
        if(db.insertWithOnConflict("observations",null,v,SQLiteDatabase.CONFLICT_IGNORE)!=-1L) count++ }; db.setTransactionSuccessful() } finally { db.endTransaction() }; return count }
    fun count():Int { readableDatabase.rawQuery("SELECT COUNT(*) FROM observations",null).use { return if(it.moveToFirst())it.getInt(0) else 0 } }
}
