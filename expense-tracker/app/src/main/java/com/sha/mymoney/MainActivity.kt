package com.sha.mymoney

import com.example.liquidglass.LiquidGlassTabBar
import com.example.liquidglass.LiquidGlassView

import android.app.*
import android.animation.ValueAnimator
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.content.ContentValues
import android.provider.MediaStore
import android.os.Environment
import android.content.Intent
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.graphics.*
import android.view.*
import android.widget.*
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.*
import java.io.ByteArrayOutputStream
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import androidx.dynamicanimation.animation.DynamicAnimation
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce

private var STYLE_INDEX = 3
private val STYLE_NAMES = listOf("Material You","Glassmorphism","Liquid Glass","Neumorphism","Bento Grid","Neo-Brutalism","Claymorphism","Modern Skeuomorphism","Cyberpunk / Neon HUD","Swiss Minimalist","Experimental · Power Wizard","OriginOS","Samsung One UI")
private val PALETTE_NAMES = listOf("System default","Light","Ocean blue","Emerald","Violet","Amber","Rose","Teal","Crimson","Indigo","Mint","Sunset","Graphite","Arctic","Copper")
private val PALETTE_BASES = intArrayOf(0xFF4D9FFF.toInt(),0xFF4D9FFF.toInt(),0xFF2878D0.toInt(),0xFF168A67.toInt(),0xFF7954C8.toInt(),0xFFD99A19.toInt(),0xFFD85E91.toInt(),0xFF159E9A.toInt(),0xFFC84250.toInt(),0xFF5364C9.toInt(),0xFF63A94F.toInt(),0xFFE47742.toInt(),0xFF7B8794.toInt(),0xFF2798C5.toInt(),0xFFAD6738.toInt())
private var BG = 0xFF080E1B.toInt()
private var PANEL = 0xFF111D31.toInt()
private var GOLD = 0xFF4D9FFF.toInt()
private var MUTED = 0xFF9CB2CE.toInt()
private var TEXT_PRIMARY = Color.WHITE
private var BORDER = 0xFF26364A.toInt()
private var ACCENT_TEXT = Color.WHITE
private var COLORS = intArrayOf(0xFF4D9FFF.toInt(),0xFF37C7F4.toInt(),0xFF8B9BFF.toInt(),0xFF54D6B0.toInt(),0xFFFFC857.toInt(),0xFFB58BFF.toInt(),0xFFFF7AA8.toInt(),0xFF66D9E8.toInt(),0xFF9AD86B.toInt(),0xFFFF9A65.toInt())
private val CUSTOM_CATEGORY_ICONS=mutableMapOf<String,String>()
private fun categoryIcon(name:String):String=CUSTOM_CATEGORY_ICONS[name]?.takeIf{it.isNotBlank()}?:when(name.lowercase(Locale.ROOT)){"food","groceries","restaurant"->"🍔";"transport","travel","fuel"->"🚗";"shopping","clothes"->"🛍️";"bills","utilities","rent"->"🧾";"health","medical"->"💊";"entertainment","movies"->"🎬";"salary","income"->"💰";"education"->"📚";"home"->"🏠";"subscriptions"->"📱";"cash"->"💵";"bank"->"🏦";"savings"->"🐷";else->"✨"}

data class Tx(val id:Long,val title:String,val amount:Double,val kind:String,val category:String,val date:String,val account:String)
data class Budget(val id:Long,val category:String,val amount:Double,val period:String)
data class Account(val id:Long,val name:String,val opening:Double)
data class Bill(val id:Long,val title:String,val amount:Double,val category:String,val dueDate:String,val frequency:String,val account:String)

class Store(c:android.content.Context):SQLiteOpenHelper(c,"mymoney.db",null,6) {
 override fun onCreate(db:SQLiteDatabase) {
  db.execSQL("CREATE TABLE tx(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,amount REAL,kind TEXT,category TEXT,date TEXT,account TEXT DEFAULT 'Cash')")
  db.execSQL("CREATE TABLE categories(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT UNIQUE,kind TEXT DEFAULT 'Both',icon TEXT DEFAULT '')")
  db.execSQL("CREATE TABLE accounts(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT UNIQUE,opening REAL DEFAULT 0)")
  db.execSQL("CREATE TABLE budgets(id INTEGER PRIMARY KEY AUTOINCREMENT,category TEXT UNIQUE,amount REAL,period TEXT DEFAULT 'Month')")
  db.execSQL("CREATE TABLE bills(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,amount REAL,category TEXT,dueDate TEXT,frequency TEXT,account TEXT)")
  seed(db)
  createIndexes(db)
 }
 private fun createIndexes(db:SQLiteDatabase){
  db.execSQL("CREATE INDEX IF NOT EXISTS idx_tx_date_id ON tx(date DESC,id DESC)")
  db.execSQL("CREATE INDEX IF NOT EXISTS idx_tx_account_kind ON tx(account,kind)")
  db.execSQL("CREATE INDEX IF NOT EXISTS idx_tx_category_kind_date ON tx(category,kind,date)")
  db.execSQL("CREATE INDEX IF NOT EXISTS idx_bills_due_date_id ON bills(dueDate,id)")
 }
 private fun seed(db:SQLiteDatabase) {
  listOf("Food","Transport","Shopping","Bills","Health","Entertainment","Salary","Other").forEach{db.execSQL("INSERT OR IGNORE INTO categories(name,kind) VALUES(?,?)",arrayOf(it,if(it=="Salary")"Income" else "Expense"))}
  db.execSQL("INSERT OR IGNORE INTO accounts(name,opening) VALUES('Cash',0)")
 }
 override fun onUpgrade(db:SQLiteDatabase,old:Int,now:Int) {
  if(old<2){try{db.execSQL("ALTER TABLE tx ADD COLUMN account TEXT DEFAULT 'Cash'")}catch(_:Exception){}}
  if(old<3){db.execSQL("CREATE TABLE IF NOT EXISTS categories(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT UNIQUE,kind TEXT DEFAULT 'Both')");db.execSQL("CREATE TABLE IF NOT EXISTS accounts(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT UNIQUE,opening REAL DEFAULT 0)");db.execSQL("CREATE TABLE IF NOT EXISTS budgets(id INTEGER PRIMARY KEY AUTOINCREMENT,category TEXT UNIQUE,amount REAL,period TEXT DEFAULT 'Month')");seed(db)}
  if(old<4){db.execSQL("CREATE TABLE IF NOT EXISTS bills(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,amount REAL,category TEXT,dueDate TEXT,frequency TEXT,account TEXT)")}
  if(old<5){try{db.execSQL("ALTER TABLE categories ADD COLUMN icon TEXT DEFAULT ''")}catch(_:Exception){}}
  if(old<6){createIndexes(db)}
 }
 fun all():List<Tx>{val a=mutableListOf<Tx>();readableDatabase.rawQuery("SELECT id,title,amount,kind,category,date,COALESCE(account,'Cash') FROM tx ORDER BY date DESC,id DESC",null).use{while(it.moveToNext())a+=Tx(it.getLong(0),it.getString(1),it.getDouble(2),it.getString(3),it.getString(4),it.getString(5),it.getString(6))};return a}
 fun save(t:Tx){if(t.id==0L)writableDatabase.execSQL("INSERT INTO tx(title,amount,kind,category,date,account) VALUES(?,?,?,?,?,?)",arrayOf(t.title,t.amount,t.kind,t.category,t.date,t.account)) else writableDatabase.execSQL("UPDATE tx SET title=?,amount=?,kind=?,category=?,date=?,account=? WHERE id=?",arrayOf(t.title,t.amount,t.kind,t.category,t.date,t.account,t.id))}
 fun remove(id:Long){writableDatabase.delete("tx","id=?",arrayOf(id.toString()))}
 fun categories():List<String>{val a=mutableListOf<String>();CUSTOM_CATEGORY_ICONS.clear();readableDatabase.rawQuery("SELECT name,COALESCE(icon,'') FROM categories ORDER BY name",null).use{while(it.moveToNext()){a+=it.getString(0);val icon=it.getString(1);if(icon.isNotBlank())CUSTOM_CATEGORY_ICONS[it.getString(0)]=icon}};return a}
 fun addCategory(n:String,icon:String=""){writableDatabase.execSQL("INSERT OR IGNORE INTO categories(name,kind,icon) VALUES(?,'Both',?)",arrayOf(n,icon));if(icon.isNotBlank())CUSTOM_CATEGORY_ICONS[n]=icon}
 fun deleteCategory(n:String){writableDatabase.delete("categories","name=?",arrayOf(n))}
 fun accounts():List<Account>{val a=mutableListOf<Account>();readableDatabase.rawQuery("SELECT id,name,opening FROM accounts ORDER BY name",null).use{while(it.moveToNext())a+=Account(it.getLong(0),it.getString(1),it.getDouble(2))};return a}
 fun saveAccount(id:Long,n:String,v:Double){if(id==0L)writableDatabase.execSQL("INSERT OR IGNORE INTO accounts(name,opening) VALUES(?,?)",arrayOf(n,v)) else {val db=writableDatabase;val oldName=readableDatabase.rawQuery("SELECT name FROM accounts WHERE id=?",arrayOf(id.toString())).use{if(it.moveToFirst())it.getString(0) else null};db.beginTransaction();try{db.execSQL("UPDATE accounts SET name=?,opening=? WHERE id=?",arrayOf(n,v,id));if(oldName!=null&&oldName!=n){db.execSQL("UPDATE tx SET account=? WHERE account=?",arrayOf(n,oldName));db.execSQL("UPDATE bills SET account=? WHERE account=?",arrayOf(n,oldName))};db.setTransactionSuccessful()}finally{db.endTransaction()}}}
 fun deleteAccount(id:Long){writableDatabase.delete("accounts","id=?",arrayOf(id.toString()))}
 fun budgets():List<Budget>{val a=mutableListOf<Budget>();readableDatabase.rawQuery("SELECT id,category,amount,period FROM budgets ORDER BY category",null).use{while(it.moveToNext())a+=Budget(it.getLong(0),it.getString(1),it.getDouble(2),it.getString(3))};return a}
 fun saveBudget(id:Long,c:String,v:Double,p:String){writableDatabase.execSQL("INSERT OR REPLACE INTO budgets(id,category,amount,period) VALUES(COALESCE((SELECT id FROM budgets WHERE category=?),?),?,?,?)",arrayOf(c,if(id==0L)null else id,c,v,p))}
 fun deleteBudget(id:Long){writableDatabase.delete("budgets","id=?",arrayOf(id.toString()))}
 fun bills():List<Bill>{val a=mutableListOf<Bill>();readableDatabase.rawQuery("SELECT id,title,amount,category,dueDate,frequency,account FROM bills ORDER BY dueDate,id",null).use{while(it.moveToNext())a+=Bill(it.getLong(0),it.getString(1),it.getDouble(2),it.getString(3),it.getString(4),it.getString(5),it.getString(6))};return a}
 fun saveBill(b:Bill){if(b.id==0L)writableDatabase.execSQL("INSERT INTO bills(title,amount,category,dueDate,frequency,account) VALUES(?,?,?,?,?,?)",arrayOf(b.title,b.amount,b.category,b.dueDate,b.frequency,b.account))else writableDatabase.execSQL("UPDATE bills SET title=?,amount=?,category=?,dueDate=?,frequency=?,account=? WHERE id=?",arrayOf(b.title,b.amount,b.category,b.dueDate,b.frequency,b.account,b.id))}
 fun deleteBill(id:Long){writableDatabase.delete("bills","id=?",arrayOf(id.toString()))}
 fun restoreTransactions(rows:List<Tx>){
  val db=writableDatabase
  db.beginTransaction()
  try{
   db.execSQL("INSERT OR IGNORE INTO accounts(name,opening) VALUES('Cash',0)")
   db.delete("tx",null,null)
   rows.forEach{t->
    db.execSQL("INSERT OR IGNORE INTO categories(name,kind) VALUES(?,?)",arrayOf(t.category,if(t.kind=="Income")"Income" else "Expense"))
    db.execSQL("INSERT OR IGNORE INTO accounts(name,opening) VALUES(?,0)",arrayOf(t.account))
    db.execSQL("INSERT INTO tx(title,amount,kind,category,date,account) VALUES(?,?,?,?,?,?)",arrayOf(t.title,t.amount,t.kind,t.category,t.date,t.account))
   }
   db.setTransactionSuccessful()
  }finally{db.endTransaction()}
 }
 fun createBackupJson():String {
  val root=JSONObject().put("app","LoganTech Expenses Tracker").put("formatVersion",1).put("createdAt",java.time.Instant.now().toString())
  root.put("transactions",JSONArray().apply{all().forEach{t->put(JSONObject().put("id",t.id).put("title",t.title).put("amount",t.amount).put("kind",t.kind).put("category",t.category).put("date",t.date).put("account",t.account))}})
  val categoryKinds=linkedMapOf<String,String>()
  readableDatabase.rawQuery("SELECT name,kind FROM categories ORDER BY name",null).use{while(it.moveToNext())categoryKinds[it.getString(0)]=it.getString(1)}
  all().forEach{categoryKinds.putIfAbsent(it.category,"Both")}
  bills().forEach{categoryKinds.putIfAbsent(it.category,"Both")}
  budgets().forEach{categoryKinds.putIfAbsent(it.category,"Both")}
  root.put("categories",JSONArray().apply{categoryKinds.forEach{(name,kind)->put(JSONObject().put("name",name).put("kind",kind).put("icon",CUSTOM_CATEGORY_ICONS[name]?: ""))}})
  root.put("accounts",JSONArray().apply{accounts().forEach{a->put(JSONObject().put("id",a.id).put("name",a.name).put("opening",a.opening))}})
  root.put("budgets",JSONArray().apply{budgets().forEach{b->put(JSONObject().put("id",b.id).put("category",b.category).put("amount",b.amount).put("period",b.period))}})
  root.put("bills",JSONArray().apply{bills().forEach{b->put(JSONObject().put("id",b.id).put("title",b.title).put("amount",b.amount).put("category",b.category).put("dueDate",b.dueDate).put("frequency",b.frequency).put("account",b.account))}})
  return root.toString(2)
 }
 fun restoreBackupJson(source:String) {
  val root=JSONObject(source)
  require(root.optString("app")=="LoganTech Expenses Tracker"){"This file is not a LoganTech Expenses Tracker backup."}
  require(root.optInt("formatVersion",0)==1){"Unsupported backup version."}
  val txs=root.optJSONArray("transactions")?:throw IllegalArgumentException("Backup is missing transactions.")
  val cats=root.optJSONArray("categories")?:throw IllegalArgumentException("Backup is missing categories.")
  val accs=root.optJSONArray("accounts")?:throw IllegalArgumentException("Backup is missing accounts.")
  val buds=root.optJSONArray("budgets")?:throw IllegalArgumentException("Backup is missing budgets.")
  val billRows=root.optJSONArray("bills")?:throw IllegalArgumentException("Backup is missing bills.")
  require(accs.length()>0){"Backup must contain at least one account."}
  val seenTx=HashSet<Long>();val seenAcc=HashSet<Long>();val seenBud=HashSet<Long>();val seenBills=HashSet<Long>()
  for(i in 0 until txs.length()){val o=txs.getJSONObject(i);val id=o.getLong("id");val amount=o.getDouble("amount");require(id>0&&seenTx.add(id)){"Invalid or duplicate transaction ID."};require(amount.isFinite()&&amount>0){"Invalid transaction amount."};require(o.getString("kind")=="Income"||o.getString("kind")=="Expense"){"Invalid transaction type."};LocalDate.parse(o.getString("date"));require(o.getString("title").isNotBlank()&&o.getString("category").isNotBlank()&&o.getString("account").isNotBlank()){"Incomplete transaction record."}}
  for(i in 0 until cats.length()){val o=cats.getJSONObject(i);require(o.getString("name").isNotBlank()){"Invalid category."}}
  for(i in 0 until accs.length()){val o=accs.getJSONObject(i);val id=o.getLong("id");require(id>0&&seenAcc.add(id)&&o.getString("name").isNotBlank()&&o.getDouble("opening").isFinite()){"Invalid account record."}}
  for(i in 0 until buds.length()){val o=buds.getJSONObject(i);val id=o.getLong("id");require(id>0&&seenBud.add(id)&&o.getString("category").isNotBlank()&&o.getDouble("amount").isFinite()&&o.getDouble("amount")>0){"Invalid budget record."};require(o.getString("period") in listOf("Week","Month","Year")){"Invalid budget period."}}
  val categoryNames=(0 until cats.length()).map{cats.getJSONObject(it).getString("name")}.toHashSet()
  val accountNames=(0 until accs.length()).map{accs.getJSONObject(it).getString("name")}.toHashSet()
  for(i in 0 until txs.length()){val o=txs.getJSONObject(i);require(o.getString("category") in categoryNames){"A transaction refers to a category missing from the backup."};require(o.getString("account") in accountNames){"A transaction refers to an account missing from the backup."}}
  for(i in 0 until buds.length()){val o=buds.getJSONObject(i);require(o.getString("category") in categoryNames){"A budget refers to a category missing from the backup."}}
  for(i in 0 until billRows.length()){val o=billRows.getJSONObject(i);val id=o.getLong("id");require(id>0&&seenBills.add(id)&&o.getString("title").isNotBlank()&&o.getDouble("amount").isFinite()&&o.getDouble("amount")>0){"Invalid bill record."};LocalDate.parse(o.getString("dueDate"));require(o.getString("frequency") in listOf("One-time","Weekly","Monthly","Yearly")){"Invalid bill frequency."};require(o.getString("category") in categoryNames&&o.getString("account") in accountNames){"A bill refers to a missing category or account."}}
  val db=writableDatabase
  db.beginTransaction()
  try {
   db.delete("tx",null,null);db.delete("categories",null,null);db.delete("accounts",null,null);db.delete("budgets",null,null);db.delete("bills",null,null)
   for(i in 0 until cats.length()){val o=cats.getJSONObject(i);db.execSQL("INSERT INTO categories(name,kind,icon) VALUES(?,?,?)",arrayOf(o.getString("name"),o.optString("kind","Both"),o.optString("icon","")))}
   for(i in 0 until accs.length()){val o=accs.getJSONObject(i);db.execSQL("INSERT INTO accounts(id,name,opening) VALUES(?,?,?)",arrayOf(o.getLong("id"),o.getString("name"),o.getDouble("opening")))}
   for(i in 0 until txs.length()){val o=txs.getJSONObject(i);db.execSQL("INSERT INTO tx(id,title,amount,kind,category,date,account) VALUES(?,?,?,?,?,?,?)",arrayOf(o.getLong("id"),o.getString("title"),o.getDouble("amount"),o.getString("kind"),o.getString("category"),o.getString("date"),o.getString("account")))}
   for(i in 0 until buds.length()){val o=buds.getJSONObject(i);db.execSQL("INSERT INTO budgets(id,category,amount,period) VALUES(?,?,?,?)",arrayOf(o.getLong("id"),o.getString("category"),o.getDouble("amount"),o.getString("period")))}
   for(i in 0 until billRows.length()){val o=billRows.getJSONObject(i);db.execSQL("INSERT INTO bills(id,title,amount,category,dueDate,frequency,account) VALUES(?,?,?,?,?,?,?)",arrayOf(o.getLong("id"),o.getString("title"),o.getDouble("amount"),o.getString("category"),o.getString("dueDate"),o.getString("frequency"),o.getString("account")))}
   db.setTransactionSuccessful()
  } finally {db.endTransaction()}
 }

}

private class LiquidGlassDrawable(
 private val fill:Int,private val accent:Int,private val radius:Float,private val density:Float,private val prominent:Boolean=false
):android.graphics.drawable.Drawable(){
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun draw(canvas:Canvas){
  val b=bounds;val rect=RectF(b.left+1.5f*density,b.top+1.5f*density,b.right-1.5f*density,b.bottom-1.5f*density)
  if(rect.width()<=0f||rect.height()<=0f)return
  val r=radius
  paint.style=Paint.Style.FILL;paint.shader=null;paint.color=0x18000000
  canvas.drawRoundRect(RectF(rect.left,rect.top+3*density,rect.right,rect.bottom+3*density),r,r,paint)
  paint.color=fill;canvas.drawRoundRect(rect,r,r,paint)
  // Milky diffusion layer: keeps the backdrop visible while softening contrast like frosted glass.
  paint.shader=LinearGradient(rect.left,rect.top,rect.right,rect.bottom,
   intArrayOf(if(prominent)0x64FFFFFF else 0x50FFFFFF,Color.argb(if(prominent)58 else 42,Color.red(accent),Color.green(accent),Color.blue(accent)),0x26000000),
   floatArrayOf(0f,0.54f,1f),Shader.TileMode.CLAMP)
  canvas.drawRoundRect(rect,r,r,paint);paint.shader=null
  paint.color=0x20FFFFFF
  canvas.drawRoundRect(rect,r,r,paint)
  val save=canvas.save();canvas.clipPath(Path().apply{addRoundRect(rect,r,r,Path.Direction.CW)})
  val glow=RectF(rect.left-rect.width()*0.12f,rect.top-rect.height()*0.55f,rect.right+rect.width()*0.12f,rect.top+rect.height()*0.52f)
  paint.shader=RadialGradient(rect.left+rect.width()*0.28f,rect.top,rect.width()*0.82f,intArrayOf(0x38FFFFFF,0x10FFFFFF,0x00000000),null,Shader.TileMode.CLAMP)
  canvas.drawOval(glow,paint);paint.shader=null;paint.color=0x12FFFFFF
  canvas.drawRoundRect(RectF(rect.left+2*density,rect.top+2*density,rect.right-2*density,rect.top+rect.height()*0.16f),r,r,paint)
  canvas.restoreToCount(save)
  paint.style=Paint.Style.STROKE;paint.strokeWidth=1f*density
  paint.shader=LinearGradient(rect.left,rect.top,rect.right,rect.bottom,intArrayOf(0xBFFFFFFF.toInt(),Color.argb(100,Color.red(accent),Color.green(accent),Color.blue(accent)),0x66FFFFFF),null,Shader.TileMode.CLAMP)
  canvas.drawRoundRect(rect,r,r,paint);paint.shader=null;paint.color=0x36FFFFFF;paint.strokeWidth=0.7f*density
  canvas.drawRoundRect(RectF(rect.left+2*density,rect.top+2*density,rect.right-2*density,rect.bottom-2*density),maxOf(0f,r-2*density),maxOf(0f,r-2*density),paint)
  paint.style=Paint.Style.FILL
 }
 override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
 override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
 @Suppress("DEPRECATION") override fun getOpacity():Int=android.graphics.PixelFormat.TRANSLUCENT
}

private class NeumorphicSurfaceDrawable(
 private val fill:Int,private val radius:Float,private val density:Float,
 private val lightShadow:Int,private val darkShadow:Int
):android.graphics.drawable.Drawable(){
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun draw(canvas:Canvas){
  val inset=12f*density
  val b=bounds
  val rect=RectF(b.left+inset,b.top+inset,b.right-inset,b.bottom-inset)
  if(rect.width()<=0f||rect.height()<=0f)return
  paint.style=Paint.Style.FILL;paint.color=fill
  paint.setShadowLayer(10f*density,5f*density,5f*density,darkShadow)
  canvas.drawRoundRect(rect,radius,radius,paint)
  paint.setShadowLayer(10f*density,-5f*density,-5f*density,lightShadow)
  canvas.drawRoundRect(rect,radius,radius,paint)
  paint.clearShadowLayer();paint.color=fill
  canvas.drawRoundRect(rect,radius,radius,paint)
 }
 override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
 override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
 @Suppress("DEPRECATION") override fun getOpacity():Int=android.graphics.PixelFormat.TRANSLUCENT
}
private class NeumorphicPressedDrawable(
 private val fill:Int,private val radius:Float,private val density:Float,
 private val highlight:Int,private val edge:Int
):android.graphics.drawable.Drawable(){
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 override fun draw(canvas:Canvas){
  val b=bounds
  val r=RectF(b.left+2*density,b.top+2*density,b.right-2*density,b.bottom-2*density)
  paint.color=fill;paint.style=Paint.Style.FILL
  paint.setShadowLayer(5*density,2*density,2*density,edge)
  canvas.drawRoundRect(r,radius,radius,paint)
  paint.clearShadowLayer();paint.color=fill
  canvas.drawRoundRect(r,radius,radius,paint)
  paint.color=highlight;paint.style=Paint.Style.STROKE;paint.strokeWidth=1*density
  canvas.drawRoundRect(r,radius,radius,paint);paint.style=Paint.Style.FILL
 }
 override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
 override fun setColorFilter(colorFilter:ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
 @Suppress("DEPRECATION") override fun getOpacity():Int=android.graphics.PixelFormat.TRANSLUCENT
}

class MainActivity:Activity(){
 private lateinit var store:Store
 private lateinit var root:LinearLayout
 private var tab=0
 private var period="Month"
 private var chosenCategory:String?=null
 private var exportFormat="pdf"
 private var styleChoice=3
 private var paletteChoice=0
 private var darkThemeActive=false
 private var neoLightShadow=Color.WHITE
 private var neoDarkShadow=0xFFB8C1CD.toInt()
 private var neoPressedFill=0xFFDDE4ED.toInt()
 private var neoEdge=0xFFB8C1CD.toInt()
 private fun applyTheme(){
  val uiPrefs=getSharedPreferences("logantech_ui",MODE_PRIVATE)
  styleChoice=uiPrefs.getInt("ui_style_choice",3).coerceIn(0,STYLE_NAMES.lastIndex)
  paletteChoice=uiPrefs.getInt("theme_choice",0).coerceIn(0,PALETTE_NAMES.lastIndex)
  STYLE_INDEX=styleChoice
  val systemDark=(resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK)==android.content.res.Configuration.UI_MODE_NIGHT_YES
  val dark=when(styleChoice){0,2,3,12->systemDark;1,7,8,10->true;else->false}
  darkThemeActive=dark
  val accents=intArrayOf(0xFF6750A4.toInt(),0xFF8DD9FF.toInt(),0xFF6DEBFF.toInt(),0xFF4D9FFF.toInt(),0xFF23866A.toInt(),0xFFFF4D4D.toInt(),0xFFE98AB8.toInt(),0xFFE5B86B.toInt(),0xFF00F5FF.toInt(),0xFF171717.toInt(),0xFF8B5CF6.toInt(),0xFF4E9D83.toInt(),0xFF2563EB.toInt())
  val backgrounds=intArrayOf(if(dark)0xFF14121B.toInt() else 0xFFF5F2FA.toInt(),0xFF0B1424.toInt(),if(dark)0xFF101B2B.toInt() else 0xFFEAF1FA.toInt(),if(dark)0xFF080E1B.toInt() else 0xFFE8EDF4.toInt(),0xFFF0F2F5.toInt(),0xFFFFF3CF.toInt(),0xFFF2EAF7.toInt(),0xFF252B33.toInt(),0xFF05050B.toInt(),0xFFFAFAF8.toInt(),0xFF090817.toInt(),0xFF101D2A.toInt(),if(dark)0xFF101114.toInt() else 0xFFF4F6FA.toInt())
  val panels=intArrayOf(if(dark)0xFF24212D.toInt() else Color.WHITE,0xAA263B55.toInt(),if(dark)0xB824344B.toInt() else 0xB8FFFFFF.toInt(),if(dark)0xFF111D31.toInt() else 0xFFE8EDF4.toInt(),Color.WHITE,0xFFFFD84D.toInt(),0xFFFFF9FD.toInt(),0xFF414B56.toInt(),0xFF101020.toInt(),Color.WHITE,0xDD211A3B.toInt(),0xD92A4B47.toInt(),if(dark)0xFF20242C.toInt() else Color.WHITE)
  val foregrounds=intArrayOf(if(dark)Color.WHITE else 0xFF211D29.toInt(),Color.WHITE,if(dark)0xFFF4F7FC.toInt() else 0xFF1D2939.toInt(),if(dark)Color.WHITE else 0xFF172033.toInt(),0xFF20252B.toInt(),0xFF171717.toInt(),0xFF49364F.toInt(),0xFFF4F1E9.toInt(),0xFFE8FDFF.toInt(),0xFF111111.toInt(),0xFFF5F1FF.toInt(),0xFFF0FFF9.toInt(),if(dark)Color.WHITE else 0xFF20242C.toInt())
  val mutedColors=intArrayOf(if(dark)0xFFBDB5CC.toInt() else 0xFF625B71.toInt(),0xFFB6CBE0.toInt(),if(dark)0xFFB7C6D9.toInt() else 0xFF64748B.toInt(),if(dark)0xFF9CB2CE.toInt() else 0xFF53647A.toInt(),0xFF68717B.toInt(),0xFF393939.toInt(),0xFF8D748F.toInt(),0xFFBBC2C9.toInt(),0xFF77C9D2.toInt(),0xFF666666.toInt(),0xFFC7B8F5.toInt(),0xFFA9CFC1.toInt(),if(dark)0xFFB8C0CC.toInt() else 0xFF667085.toInt())
  BG=backgrounds[styleChoice];PANEL=panels[styleChoice];GOLD=accents[styleChoice];TEXT_PRIMARY=foregrounds[styleChoice];MUTED=mutedColors[styleChoice]
  val base=PALETTE_BASES[paletteChoice]
  fun harmony(offset:Float,saturation:Float=0.72f,value:Float=0.92f):Int{
   val hsv=FloatArray(3);Color.colorToHSV(base,hsv);hsv[0]=(hsv[0]+offset+360f)%360f
   hsv[1]=(hsv[1]*saturation).coerceIn(0.22f,0.9f);hsv[2]=value.coerceIn(0.3f,1f)
   return Color.HSVToColor(hsv)
  }
  GOLD=base
  val support=intArrayOf(harmony(-28f),harmony(28f),harmony(150f,0.58f,0.88f),harmony(210f,0.58f,0.88f))
  COLORS=intArrayOf(base,support[0],support[1],support[2],harmony(180f,0.55f,0.9f),support[3],harmony(90f,0.48f,0.86f),harmony(240f,0.5f,0.9f))
  fun tint(surface:Int,amount:Float):Int{
   val a=Color.alpha(surface)
   return Color.argb(a,(Color.red(surface)*(1f-amount)+Color.red(base)*amount).toInt(),(Color.green(surface)*(1f-amount)+Color.green(base)*amount).toInt(),(Color.blue(surface)*(1f-amount)+Color.blue(base)*amount).toInt())
  }
  BG=tint(BG,0.035f);PANEL=tint(PANEL,0.065f);BORDER=tint(BORDER,0.20f)
  ACCENT_TEXT=if(Color.luminance(GOLD)>0.62f)0xFF171717.toInt() else Color.WHITE
  BORDER=when(styleChoice){5->Color.BLACK;8->0xFF00AFC2.toInt();9->0xFFE2E2E0.toInt();7->0xFF697784.toInt();10->0xFF8B5CF6.toInt();11->0xFF6EA995.toInt();12->if(dark)0xFF3B414C.toInt() else 0xFFE1E5EC.toInt();else->if(dark)0xFF35465B.toInt() else 0xFFE0E3E8.toInt()}
  neoLightShadow=if(styleChoice==3&&!dark)Color.WHITE else 0xFF33445A.toInt()
  neoDarkShadow=if(styleChoice==3&&dark)0xFF030711.toInt() else if(styleChoice==3)0xFFB8C1CD.toInt() else BORDER
  neoPressedFill=if(styleChoice==3&&dark)0xFF0C1728.toInt() else if(styleChoice==3)0xFFDDE4ED.toInt() else PANEL
  neoEdge=neoDarkShadow
  // UI style owns shape and effects; selected palette owns the coordinated colour family.
  COLORS=when(styleChoice){5->intArrayOf(GOLD,0xFF171717.toInt(),COLORS[2],COLORS[3],COLORS[4],COLORS[5]);8->intArrayOf(GOLD,COLORS[4],COLORS[6],COLORS[7],COLORS[2],COLORS[3]);9->intArrayOf(GOLD,0xFF777777.toInt(),0xFFB0B0B0.toInt(),COLORS[3],COLORS[5]);else->COLORS}
  window.statusBarColor=BG;window.navigationBarColor=BG
  @Suppress("DEPRECATION")
  window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or if(dark)0 else View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
 }
 private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
 private fun tintGlass(surface:Int,accent:Int,amount:Float,alpha:Int=Color.alpha(surface)):Int=Color.argb(alpha,(Color.red(surface)*(1f-amount)+Color.red(accent)*amount).toInt(),(Color.green(surface)*(1f-amount)+Color.green(accent)*amount).toInt(),(Color.blue(surface)*(1f-amount)+Color.blue(accent)*amount).toInt())
 private fun text(s:String,size:Float=15f,color:Int=TEXT_PRIMARY):TextView=TextView(this).apply{text=s;textSize=if(STYLE_INDEX==12&&size>=19f)size+2f else size;setTextColor(color);setPadding(dp(if(STYLE_INDEX==12)14 else 12),dp(if(STYLE_INDEX==12)11 else 9),dp(if(STYLE_INDEX==12)14 else 12),dp(if(STYLE_INDEX==12)11 else 9));typeface=when(STYLE_INDEX){5->Typeface.create("sans-serif-black",Typeface.BOLD);7->Typeface.create("serif",Typeface.NORMAL);8->Typeface.create("monospace",Typeface.NORMAL);9->Typeface.create("sans-serif",if(size>=20f)Typeface.BOLD else Typeface.NORMAL);10->Typeface.create("sans-serif-rounded",if(size>=19f)Typeface.BOLD else Typeface.NORMAL);11->Typeface.create("sans-serif-medium",if(size>=19f)Typeface.BOLD else Typeface.NORMAL);12->Typeface.create("sans-serif",if(size>=20f)Typeface.BOLD else Typeface.NORMAL);else->Typeface.create("sans-serif-medium",if(size>=19f)Typeface.BOLD else Typeface.NORMAL)}}
 private fun rounded(color:Int,radius:Float=18f,stroke:Int=0):android.graphics.drawable.GradientDrawable=android.graphics.drawable.GradientDrawable().apply{setColor(color);cornerRadius=dp(if(STYLE_INDEX==5)0 else if(STYLE_INDEX==9)2 else radius.toInt()).toFloat();setStroke(dp(if(STYLE_INDEX==5)2 else 1),if(stroke!=0)stroke else BORDER)}
 private fun selectionDrawable(accent:Int,radius:Float):android.graphics.drawable.GradientDrawable=android.graphics.drawable.GradientDrawable().apply{setColor(Color.argb(if(STYLE_INDEX==2)38 else 26,Color.red(accent),Color.green(accent),Color.blue(accent)));cornerRadius=dp(radius.toInt()).toFloat();setStroke(dp(if(STYLE_INDEX==2)1 else 2),Color.argb(if(STYLE_INDEX==2)150 else 220,Color.red(accent),Color.green(accent),Color.blue(accent)))}
 private fun navGlyph(index:Int):String{
  val sets=listOf(listOf("▦","◔","◎","▤","◇","▣"),listOf("◫","◌","◉","▱","◇","▤"),listOf("◈","◉","✧","⌁","◌","◍"),listOf("◉","◍","◎","◌","◇","▣"),listOf("▦","▤","▥","▧","▨","▩"),listOf("■","◆","▲","●","✚","⬟"),listOf("⬟","●","✿","▰","⬢","✦"),listOf("▣","◉","▤","▥","▧","▦"),listOf("⌬","◉","⌖","▤","⟐","▣"),listOf("□","○","△","≡","◇","—"),listOf("✦","◈","⌘","◉","✧","⬡"),listOf("◉","▦","◌","◈","☼","▤"),listOf("▣","◉","▥","▤","◇","☰"))
  return sets[STYLE_INDEX.coerceIn(0,12)][index.coerceIn(0,5)]
 }
 private fun liquidGlass(radius:Float):android.graphics.drawable.Drawable=LiquidGlassDrawable(if(darkThemeActive)0x70202F43.toInt() else 0x78FFFFFF.toInt(),GOLD,dp(radius.toInt()).toFloat(),resources.displayMetrics.density)
 private fun liquidGlassAction(radius:Float):android.graphics.drawable.Drawable=LiquidGlassDrawable(if(darkThemeActive)0x92324E69.toInt() else 0x9CFFFFFF.toInt(),GOLD,dp(radius.toInt()).toFloat(),resources.displayMetrics.density,true)
 private fun liquidGlassBackdrop():android.graphics.drawable.Drawable=android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(if(darkThemeActive)0xFF101827.toInt() else 0xFFEAF1FA.toInt(),if(darkThemeActive)0xFF17263A.toInt() else 0xFFDCE8F6.toInt(),if(darkThemeActive)0xFF111B2A.toInt() else 0xFFF5F8FC.toInt()))
 private fun neoSurface(radius:Float=22f):android.graphics.drawable.Drawable=NeumorphicSurfaceDrawable(PANEL,dp(radius.toInt()).toFloat(),resources.displayMetrics.density,neoLightShadow,neoDarkShadow)
 private fun neoPressed(radius:Float=18f):android.graphics.drawable.Drawable=NeumorphicPressedDrawable(neoPressedFill,dp(radius.toInt()).toFloat(),resources.displayMetrics.density,neoLightShadow,neoEdge)
 private fun neumorphicBackground(radius:Float=22f):android.graphics.drawable.Drawable=if(STYLE_INDEX==3)neoSurface(radius)else rounded(PANEL,radius)
 private fun surfaceDrawable(radius:Float):android.graphics.drawable.Drawable{
  val r=dp(when(STYLE_INDEX){5->0;9->2;6,11->30;10->26;12->24;else->radius.toInt()}).toFloat()
  return when(STYLE_INDEX){
   3->neoSurface(radius)
   1->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xCC314B69.toInt(),0xAA172B45.toInt())).apply{cornerRadius=r;setStroke(dp(1),0x88D9F1FF.toInt())}
   2->liquidGlass(radius)
   5->android.graphics.drawable.GradientDrawable().apply{setColor(PANEL);cornerRadius=r;setStroke(dp(3),Color.BLACK)}
   6->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xFFFFFEFF.toInt(),0xFFF3DDF2.toInt())).apply{cornerRadius=r;setStroke(dp(1),0xFFE4CBE8.toInt())}   7->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0xFF596674.toInt(),0xFF303943.toInt(),0xFF4B5662.toInt())).apply{cornerRadius=r;setStroke(dp(2),0xFF788794.toInt())}
   8->android.graphics.drawable.GradientDrawable().apply{setColor(PANEL);cornerRadius=r;setStroke(dp(1),GOLD)}
   9->android.graphics.drawable.GradientDrawable().apply{setColor(PANEL);cornerRadius=r;setStroke(dp(1),0xFFE4E4E0.toInt())}
   10->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xDD30245A.toInt(),0xCC17142D.toInt(),0xEE111020.toInt())).apply{cornerRadius=r;setStroke(dp(1),0xAAAC8BFF.toInt())}
   11->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xDD315F58.toInt(),0xCC1D3938.toInt(),0xDD152C31.toInt())).apply{cornerRadius=r;setStroke(dp(1),0x887DE0C0.toInt())}
   12->android.graphics.drawable.GradientDrawable().apply{setColor(PANEL);cornerRadius=r;setStroke(dp(1),BORDER)}
   else->rounded(PANEL,radius,BORDER)
  } }
 private fun actionDrawable(radius:Float):android.graphics.drawable.Drawable{
  val r=dp(when(STYLE_INDEX){5->0;9->2;6,11->26;10->22;12->22;else->radius.toInt()}).toFloat()
  return when(STYLE_INDEX){
   3->neoSurface(radius)
   5->android.graphics.drawable.GradientDrawable().apply{setColor(GOLD);cornerRadius=r;setStroke(dp(3),Color.BLACK)}
   8->android.graphics.drawable.GradientDrawable().apply{setColor(0xFF15202A.toInt());cornerRadius=r;setStroke(dp(1),GOLD)}
   2->liquidGlassAction(radius)
   7->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(0xFF798895.toInt(),0xFF414C57.toInt())).apply{cornerRadius=r;setStroke(dp(2),0xFF9AA7B1.toInt())}
   6->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xFFFFE4F2.toInt(),0xFFECCCF0.toInt())).apply{cornerRadius=r;setStroke(dp(1),0xFFE0C1E5.toInt())}
   10->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xFFB99BFF.toInt(),GOLD,0xFF34245F.toInt())).apply{cornerRadius=r;setStroke(dp(1),0xFFD9C8FF.toInt())}
   11->android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,intArrayOf(0xFF8DDCC0.toInt(),GOLD,0xFF28665B.toInt())).apply{cornerRadius=r;setStroke(dp(1),0xFFC1F3DF.toInt())}
   12->rounded(GOLD,radius,BORDER)
   else->rounded(if(STYLE_INDEX==1)0xAA3B5876.toInt() else GOLD,radius,BORDER)
  }
 }
 private fun animateExpressive(view:View,pressed:Boolean){
  val scale=if(pressed)0.965f else 1f
  when(STYLE_INDEX){
   0->{SpringAnimation(view,DynamicAnimation.SCALE_X,scale).apply{spring=SpringForce(scale).apply{dampingRatio=0.58f;stiffness=SpringForce.STIFFNESS_MEDIUM};start()};SpringAnimation(view,DynamicAnimation.SCALE_Y,scale).apply{spring=SpringForce(scale).apply{dampingRatio=0.58f;stiffness=SpringForce.STIFFNESS_MEDIUM};start()}}
   1->view.animate().apply{cancel();alpha(if(pressed)0.76f else 1f);scaleX(if(pressed)0.985f else 1f);scaleY(if(pressed)0.985f else 1f);duration=190;interpolator=android.view.animation.DecelerateInterpolator();start()}
   2,6->view.animate().apply{cancel();alpha(if(pressed)0.88f else 1f);translationZ(if(pressed)dp(2).toFloat() else 0f);duration=150;interpolator=android.view.animation.DecelerateInterpolator();start()}
   3->view.animate().apply{cancel();scaleX(if(pressed)0.975f else 1f);scaleY(if(pressed)0.975f else 1f);duration=110;interpolator=android.view.animation.DecelerateInterpolator();start()}
   4->view.animate().apply{cancel();translationY(if(pressed)-dp(3).toFloat() else 0f);scaleX(if(pressed)0.985f else 1f);scaleY(if(pressed)0.985f else 1f);duration=150;start()}
   5->view.animate().apply{cancel();translationX(if(pressed)dp(3).toFloat() else 0f);duration=75;interpolator=android.view.animation.LinearInterpolator();start()}
   
   7->view.animate().apply{cancel();translationY(if(pressed)dp(2).toFloat() else 0f);scaleX(if(pressed)0.99f else 1f);scaleY(if(pressed)0.99f else 1f);duration=100;start()}
   8->view.animate().apply{cancel();translationX(if(pressed)dp(2).toFloat() else 0f);alpha(if(pressed)0.72f else 1f);duration=65;interpolator=android.view.animation.LinearInterpolator();start()}
   10->view.animate().apply{cancel();alpha(if(pressed)0.82f else 1f);translationZ(if(pressed)dp(5).toFloat() else 0f);duration=180;interpolator=android.view.animation.OvershootInterpolator(0.7f);start()}
   11->view.animate().apply{cancel();alpha(if(pressed)0.88f else 1f);translationY(if(pressed)dp(2).toFloat() else 0f);duration=170;interpolator=android.view.animation.DecelerateInterpolator();start()}
   12->view.animate().apply{cancel();alpha(if(pressed)0.86f else 1f);translationZ(if(pressed)dp(2).toFloat() else 0f);duration=130;interpolator=android.view.animation.DecelerateInterpolator();start()}
   else->view.animate().apply{cancel();alpha(if(pressed)0.82f else 1f);scaleX(if(pressed)0.99f else 1f);scaleY(if(pressed)0.99f else 1f);duration=170;interpolator=android.view.animation.DecelerateInterpolator();start()}
  }
 }
 private fun expressiveTouch(view:View){
  view.isHapticFeedbackEnabled=true
  view.setOnTouchListener{v,event->
   when(event.actionMasked){
    MotionEvent.ACTION_DOWN->{animateExpressive(v,true);v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)}
    MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->animateExpressive(v,false)
   }
   false
  }
 }
 private fun AlertDialog.Builder.showThemed():AlertDialog {
  val dialog=show()
  dialog.window?.setBackgroundDrawable(surfaceDrawable(24f))
  dialog.window?.setDimAmount(if(STYLE_INDEX==2)0.34f else if(STYLE_INDEX==10)0.58f else 0.42f)
  if(STYLE_INDEX==2&&Build.VERSION.SDK_INT>=31){dialog.window?.let{w->w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);val lp=w.attributes;lp.blurBehindRadius=dp(22);w.attributes=lp}}
  dialog.findViewById<TextView>(android.R.id.message)?.setTextColor(TEXT_PRIMARY)
  listOf(AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL).forEach{which->
   dialog.getButton(which)?.apply{setTextColor(if(STYLE_INDEX==5)Color.BLACK else GOLD);typeface=Typeface.create("sans-serif-medium",Typeface.BOLD);isAllCaps=false}
  }
  return dialog
 }
 private fun inputField():EditText=EditText(this).apply{
  val style=STYLE_INDEX.coerceIn(0,12)
  setHintTextColor(MUTED)
  setTextColor(if(style==2){if(darkThemeActive)0xFFF4F8FF.toInt() else 0xFF203047.toInt()}else if(style==5||style==8||style==10||style==11)Color.WHITE else TEXT_PRIMARY)
  textSize=14f
  typeface=Typeface.create(if(style==8)"monospace" else "sans-serif",if(style==5)Typeface.BOLD else Typeface.NORMAL)
  setPadding(dp(14),dp(11),dp(14),dp(11))
  minHeight=dp(52);minimumHeight=dp(52)
  includeFontPadding=true
  isSingleLine=true
  layoutParams=LinearLayout.LayoutParams(-1,-2).apply{setMargins(0,dp(6),0,dp(6))}
  background=when(style){
   0->rounded(PANEL,14f)
   1->rounded(0xAA1B344A.toInt(),18f)
   2->liquidGlass(18f)
   3->surfaceDrawable(16f)
   4->rounded(PANEL,12f)
   5->android.graphics.drawable.GradientDrawable().apply{setColor(0xFF101010.toInt());setCornerRadius(0f);setStroke(dp(3),GOLD)}
   6->rounded(0xFFE8E2F2.toInt(),22f)
   7->surfaceDrawable(10f)
   8->android.graphics.drawable.GradientDrawable().apply{setColor(0xFF06121B.toInt());setCornerRadius(dp(5).toFloat());setStroke(dp(2),0xFF00F5FF.toInt())}
   10->rounded(0xDD241C40.toInt(),18f,0xAAAC8BFF.toInt())
   11->rounded(0xDD21443D.toInt(),20f,0x887DE0C0.toInt())
   12->rounded(PANEL,16f,BORDER)
   else->android.graphics.drawable.GradientDrawable().apply{setColor(if(BG==Color.WHITE)Color.WHITE else PANEL);setCornerRadius(dp(2).toFloat());setStroke(dp(1),BORDER)}
  }
  if(style==3||style==6||style==7)elevation=dp(if(style==6)4 else 2).toFloat() else elevation=if(style==2)dp(2).toFloat() else 0f
  if(style==8)setHintTextColor(0xFF65AEB8.toInt())
 }
 private fun applyConsistentSpacing(group:LinearLayout){
  for(i in 0 until group.childCount){
   val child=group.getChildAt(i)
   val lp=child.layoutParams
   if(lp is android.view.ViewGroup.MarginLayoutParams){
    val horizontal=dp(3);val vertical=dp(4)
    lp.leftMargin=maxOf(lp.leftMargin,horizontal);lp.rightMargin=maxOf(lp.rightMargin,horizontal)
    lp.topMargin=maxOf(lp.topMargin,vertical);lp.bottomMargin=maxOf(lp.bottomMargin,vertical)
    child.layoutParams=lp
   }
   if(child is LinearLayout)applyConsistentSpacing(child) else if(child is LiquidGlassPanel)applyConsistentSpacing(child.panelContent)
  }
 }
 private fun button(s:String,action:()->Unit):Button=Button(this).apply{text=s;setTextColor(if(STYLE_INDEX==5)Color.BLACK else if(STYLE_INDEX==8)0xFFBFFFFF.toInt() else if(STYLE_INDEX==2){if(darkThemeActive)0xFFF4F8FF.toInt() else 0xFF19324A.toInt()}else TEXT_PRIMARY);textSize=14f;isAllCaps=false;typeface=Typeface.create(if(STYLE_INDEX==8)"monospace" else "sans-serif-medium",Typeface.BOLD);background=android.graphics.drawable.InsetDrawable(actionDrawable(when(STYLE_INDEX){5->0f;6->26f;else->20f}),0,dp(5),0,dp(5));elevation=when(STYLE_INDEX){3->0f;5->dp(5).toFloat();6->dp(7).toFloat();else->dp(3).toFloat()};if(STYLE_INDEX==3)setLayerType(View.LAYER_TYPE_SOFTWARE,null);setPadding(dp(14),dp(7),dp(14),dp(7));expressiveTouch(this);setOnClickListener{action()}}
 private inner class LiquidGlassPanel:LiquidGlassView(this@MainActivity){
  lateinit var panelContent:LinearLayout
  init{
   panelContent=LinearLayout(this@MainActivity).apply{orientation=LinearLayout.VERTICAL;clipChildren=false;clipToPadding=false}
   super.addView(panelContent,FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.WRAP_CONTENT))
   backdropSource=root
   enableBackdropBlur=true
   enableChromaticAberration=true
   enableChromaticDispersion=false
   enableShadow=true
   enableEdgeHighlight=true
   edgeHighlightBorderWidth=1.25f
   edgeHighlightOpacity=82f
   blurAmount=0.082f
   saturation=148f
   aberrationIntensity=1.35f
   cornerRadius=dp(24).toFloat()
   glassTint=if(darkThemeActive)0x55334D6B else 0x66FFFFFF
   enableAdaptiveTint=true
   enableDynamicBackground=false
   enableSensorHighlight=false
   setWillNotDraw(false)
  }
  override fun addView(child:View?){panelContent.addView(child)}
  override fun addView(child:View?,params:ViewGroup.LayoutParams?){panelContent.addView(child,params)}
  override fun addView(child:View?,index:Int){panelContent.addView(child,index)}
  override fun addView(child:View?,index:Int,params:ViewGroup.LayoutParams?){panelContent.addView(child,index,params)}
  override fun setPadding(left:Int,top:Int,right:Int,bottom:Int){
   if(::panelContent.isInitialized)panelContent.setPadding(left,top,right,bottom) else super.setPadding(left,top,right,bottom)
  }
 }
 private fun setPanelOrientation(view:ViewGroup,orientation:Int){
  if(view is LinearLayout)view.orientation=orientation else if(view is LiquidGlassPanel)view.panelContent.orientation=orientation
 }
 private fun setPanelGravity(view:ViewGroup,gravity:Int){
  if(view is LinearLayout)view.gravity=gravity else if(view is LiquidGlassPanel)view.panelContent.gravity=gravity
 }
 private fun panel():ViewGroup{
  if(STYLE_INDEX==2)return LiquidGlassPanel().apply{
   setPadding(dp(18),dp(16),dp(18),dp(16))
   elevation=dp(2).toFloat()
   expressiveTouch(this)
  }
  return LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(if(STYLE_INDEX==4)16 else 18),dp(16),dp(if(STYLE_INDEX==4)16 else 18),dp(16));background=surfaceDrawable(when(STYLE_INDEX){5->0f;6->30f;9->2f;else->24f});elevation=when(STYLE_INDEX){3->0f;5->dp(5).toFloat();6->dp(7).toFloat();7->dp(4).toFloat();else->dp(3).toFloat()};if(STYLE_INDEX==3)setLayerType(View.LAYER_TYPE_SOFTWARE,null);expressiveTouch(this)}
 }
 private fun money(v:Double)="₹"+String.format(Locale("en","IN"),"%.2f",v)
 private fun dateNow()=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
 override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);applyTheme();store=Store(this);store.categories();if(intent.getBooleanExtra("open_about",false))tab=6;scheduleMonthlyBackup();scheduleBillReminders();scheduleVersionChecks();showUpdateNotificationIfAvailable();if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),711);window.statusBarColor=BG;window.navigationBarColor=BG;@Suppress("DEPRECATION") window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;show()}
 private fun scheduleVersionChecks(){
  val constraints=Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
  val periodic=PeriodicWorkRequestBuilder<VersionCheckWorker>(7,TimeUnit.DAYS).setConstraints(constraints).build()
  WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork("logantech_version_check",ExistingPeriodicWorkPolicy.KEEP,periodic)
 }
 private fun showUpdateNotificationIfAvailable(){
  val prefs=getSharedPreferences("logantech_updates",MODE_PRIVATE)
  if(!prefs.getBoolean("update_available",false))return
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return
  val version=prefs.getString("latest_version","New version")?:"New version"
  val channel="logantech_app_updates"
  val manager=getSystemService(NOTIFICATION_SERVICE) as NotificationManager
  if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel(channel,"App updates",NotificationManager.IMPORTANCE_LOW).apply{description="Notifications when a newer LoganTech app version is available"})
  val open=Intent(this,MainActivity::class.java).apply{flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP;putExtra("open_about",true)}
  val pending=PendingIntent.getActivity(this,731,open,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  val notification=Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("LoganTech update available").setContentText("Version $version is being downloaded to your Downloads folder").setContentIntent(pending).setAutoCancel(true).setTimeoutAfter(3000).build()
  manager.notify(731,notification)
 }
 private fun scheduleMonthlyBackup(){val request=PeriodicWorkRequestBuilder<MonthlyBackupWorker>(30,TimeUnit.DAYS).build();WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork("mymoney_monthly_backup",ExistingPeriodicWorkPolicy.KEEP,request)}
 private fun scheduleBillReminders(){val request=PeriodicWorkRequestBuilder<BillReminderWorker>(24,TimeUnit.HOURS).build();WorkManager.getInstance(applicationContext).enqueueUniquePeriodicWork("logantech_bill_reminders",ExistingPeriodicWorkPolicy.KEEP,request)}
 private fun show(){
  root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=if(STYLE_INDEX==2)liquidGlassBackdrop() else android.graphics.drawable.ColorDrawable(BG);setPadding(dp(12),dp(10),dp(12),dp(10))}
  val head:ViewGroup=if(STYLE_INDEX==2)LiquidGlassPanel() else LinearLayout(this)
  setPanelOrientation(head,LinearLayout.HORIZONTAL)
  setPanelGravity(head,Gravity.CENTER_VERTICAL)
  if(STYLE_INDEX==2){(head as LiquidGlassPanel).cornerRadius=dp(24).toFloat();head.elevation=dp(2).toFloat()}else head.background=null
  head.setPadding(dp(10),dp(3),dp(10),dp(3))
  head.addView(text("LoganTech",21f,GOLD).apply{isSingleLine=true;ellipsize=android.text.TextUtils.TruncateAt.END;typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)},LinearLayout.LayoutParams(0,-2,1f))
  head.addView(text(if(tab==6)"← BACK" else "ⓘ ABOUT",11f,GOLD).apply{setOnClickListener{tab=if(tab==6)0 else 6;show()}});root.addView(head)
  val body=ScrollView(this).apply{clipToPadding=false;clipChildren=false;isFillViewport=false}
  val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;clipChildren=false;clipToPadding=false}
  body.addView(content);root.addView(body,LinearLayout.LayoutParams(-1,0,1f))
  when(tab){0->records(content);1->analysis(content);2->budgetsPage(content);3->accountsPage(content);4->categoriesPage(content);5->billsPage(content);6->aboutPage(content);7->transferHistoryPage(content)}
  if(STYLE_INDEX==2){
   val titles=listOf("Records","Analysis","Budgets","Accounts","Categories","Bills")
   val nav=LiquidGlassTabBar(this).apply{
    setTabs(titles.mapIndexed{index,title->LiquidGlassTabBar.TabItem(title,TextGlyphDrawable(navGlyph(index)))})
    selectedTintColor=GOLD
    selectedIndex=tab.coerceIn(0,5)
    cornerRadius=dp(24).toFloat()
    glassTint=if(darkThemeActive)0x66334D6B else 0x66FFFFFF
    blurAmount=0.075f
    saturation=155f
    aberrationIntensity=2.2f
    enableDynamicBackground=true
    enableAdaptiveTint=true
    enableSensorHighlight=Build.VERSION.SDK_INT>=33
    onTabSelected={index->tab=index;chosenCategory=null;show()}
   }
   root.addView(nav,LinearLayout.LayoutParams(-1,dp(76)).apply{topMargin=dp(8)})
  }else{
   val nav=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;background=surfaceDrawable(24f);elevation=if(STYLE_INDEX==3)0f else dp(5).toFloat();if(STYLE_INDEX==3)setLayerType(View.LAYER_TYPE_SOFTWARE,null);setPadding(dp(7),dp(7),dp(7),dp(7))}
   val labels=listOf("📒  Records","📊  Analysis","🎯  Budgets","🏦  Accounts","🎨  Categories","🧾  Bills")
   val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER}
   for(index in 0..5){
    val glyph=navGlyph(index)
    val item=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setPadding(dp(2),dp(5),dp(2),dp(5));background=if(tab==index){if(STYLE_INDEX==2)liquidGlassAction(18f)else selectionDrawable(GOLD,18f)}else null;setOnClickListener{tab=index;chosenCategory=null;show()}}
    item.addView(text(glyph,17f,if(tab==index)GOLD else MUTED).apply{gravity=Gravity.CENTER;setPadding(0,0,0,dp(1))})
    item.addView(text(listOf("Records","Analysis","Budgets","Accounts","Categories","Bills")[index],if(STYLE_INDEX==12)10f else 8.5f,TEXT_PRIMARY).apply{gravity=Gravity.CENTER;setPadding(0,0,0,0);isSingleLine=true;maxLines=1;includeFontPadding=false;ellipsize=android.text.TextUtils.TruncateAt.END})
    row.addView(item,LinearLayout.LayoutParams(0,dp(52),1f).apply{setMargins(dp(1),0,dp(1),0)})
   }
   nav.addView(row,LinearLayout.LayoutParams(-1,dp(52)))
   root.addView(nav,LinearLayout.LayoutParams(-1,-2).apply{topMargin=dp(8)})
 
  }
  applyConsistentSpacing(content)
  setContentView(root)
  root.alpha=0f;root.translationY=if(STYLE_INDEX==4)dp(18).toFloat() else 0f
  val entrance=root.animate().alpha(1f).translationY(0f).setDuration(when(STYLE_INDEX){2,6->220;5,8->90;9->120;else->180}).setInterpolator(when(STYLE_INDEX){5,8->android.view.animation.LinearInterpolator();else->android.view.animation.DecelerateInterpolator()});entrance.start()
  root.setOnApplyWindowInsetsListener{view,insets->
   val left=insets.systemWindowInsetLeft;val top=insets.systemWindowInsetTop
   val right=insets.systemWindowInsetRight;val bottom=insets.systemWindowInsetBottom
   view.setPadding(dp(12)+left,dp(10)+top,dp(12)+right,dp(10)+bottom)
   insets.consumeSystemWindowInsets()
  }
  root.requestApplyInsets()
 }
 private fun aboutPage(c:LinearLayout){
  c.addView(text("ABOUT THIS APP",12f,MUTED))
  val hero=panel().apply{setPanelGravity(this,Gravity.CENTER);setPadding(dp(20),dp(22),dp(20),dp(22));if(STYLE_INDEX!=2)background=surfaceDrawable(30f)}
  hero.addView(text("LOGANTECH",25f,if(darkThemeActive)Color.WHITE else 0xFF172033.toInt()).apply{gravity=Gravity.CENTER;typeface=Typeface.create("sans-serif-black",Typeface.BOLD)})
  hero.addView(text("EXPENSES TRACKER",14f,GOLD).apply{gravity=Gravity.CENTER})
  hero.addView(text("VIBE CODED BY POWER WIZARD LABZ",15f,0xFF72D6A8.toInt()).apply{gravity=Gravity.CENTER;setPadding(dp(4),dp(18),dp(4),dp(8));typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)})
  c.addView(hero)
  val details=panel()
  details.addView(text("Your money. Your overview.",18f,GOLD))
  details.addView(text("Track income, expenses, budgets, accounts and recurring bills in one place. Your financial data is stored locally on this device.",13f,MUTED))
  val version=try{packageManager.getPackageInfo(packageName,0).versionName?: "Unknown"}catch(_:Exception){"Unknown"}
  details.addView(text("Version  $version",12f,MUTED))
  c.addView(details)
  c.addView(button("❔  How to use"){showHowToDialog()})
  c.addView(text("VISUAL STYLE",12f,MUTED))
  val themePanel=panel()
  themePanel.addView(text("Choose your interface",19f,GOLD))
  themePanel.addView(text("Thirteen independent visual systems. Your transactions, calculations and app features stay exactly the same when you switch.",12f,MUTED))
  val chips=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  for(i in STYLE_NAMES.indices step 2){
   val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
   for(j in i until minOf(i+2,STYLE_NAMES.size)){
    val selected=styleChoice==j
    val chip=Button(this).apply{text=String.format(Locale.US,"%02d  %s",j+1,STYLE_NAMES[j]);textSize=10f;isAllCaps=false;gravity=Gravity.CENTER;setTextColor(if(selected)TEXT_PRIMARY else MUTED);background=if(selected)selectionDrawable(GOLD,14f)else surfaceDrawable(14f);setPadding(dp(3),dp(3),dp(3),dp(3));minHeight=dp(44);minimumHeight=dp(44);expressiveTouch(this);setOnClickListener{getSharedPreferences("logantech_ui",MODE_PRIVATE).edit().putInt("ui_style_choice",j).apply();applyTheme();show()}}
    row.addView(chip,LinearLayout.LayoutParams(0,dp(46),1f).apply{setMargins(dp(5),dp(4),dp(5),dp(4))})
   }
   if(STYLE_NAMES.size-i<2)row.addView(View(this),LinearLayout.LayoutParams(0,dp(46),1f))
   chips.addView(row)
  }
  themePanel.addView(chips)
  themePanel.addView(text("Current style: "+STYLE_NAMES[styleChoice]+". Style changes affect presentation only; existing data and feature behaviour are shared.",11f,MUTED))
  c.addView(themePanel)
  c.addView(text("THEME PALETTE",12f,MUTED))
  val palettePanel=panel()
  palettePanel.addView(text("Choose your colour harmony",19f,GOLD))
  palettePanel.addView(text("15 coordinated colour palettes, each with a dominant hue and supporting colour-wheel harmonies. The visual style and palette are saved independently.",12f,MUTED))
  val paletteGrid=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  for(i in PALETTE_NAMES.indices step 3){
   val row=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL}
   for(j in i until minOf(i+3,PALETTE_NAMES.size)){
    val selected=paletteChoice==j;val swatch=PALETTE_BASES[j]
    val chip=Button(this).apply{
     text="●  "+PALETTE_NAMES[j];textSize=9f;isAllCaps=false;gravity=Gravity.CENTER
     setTextColor(if(selected)TEXT_PRIMARY else MUTED)
     background=if(selected)selectionDrawable(swatch,12f)else rounded(PANEL,12f,BORDER)
     setPadding(dp(2),dp(2),dp(2),dp(2));minHeight=dp(38);minimumHeight=dp(38);expressiveTouch(this)
     setOnClickListener{getSharedPreferences("logantech_ui",MODE_PRIVATE).edit().putInt("theme_choice",j).apply();applyTheme();show()}
    }
    row.addView(chip,LinearLayout.LayoutParams(0,dp(40),1f).apply{setMargins(dp(5),dp(4),dp(5),dp(4))})
   }
   if(PALETTE_NAMES.size-i<3)row.addView(View(this),LinearLayout.LayoutParams(0,dp(40),(3-(PALETTE_NAMES.size-i)).toFloat()))
   paletteGrid.addView(row)
  }
  palettePanel.addView(paletteGrid)
  palettePanel.addView(text("Selected palette: "+PALETTE_NAMES[paletteChoice]+"  •  UI design: "+STYLE_NAMES[styleChoice],11f,MUTED))
  c.addView(palettePanel)
  val updates=getSharedPreferences("logantech_updates",MODE_PRIVATE)
  val updatePanel=panel()
  updatePanel.addView(text("APP UPDATES",11f,MUTED))
  val available=updates.getBoolean("update_available",false)
  val latest=updates.getString("latest_version","")?:""
  val checked=updates.getLong("last_check_time",0L)
  val status=updates.getString("download_status","")?:""
  updatePanel.addView(text(if(available)"⬇  Update found • v$latest" else "✓  No newer version detected",16f,if(available)GOLD else 0xFF72D6A8.toInt()))
  if(status.isNotBlank())updatePanel.addView(text(status,12f,MUTED))
  updatePanel.addView(text(if(checked>0)"Last checked • "+SimpleDateFormat("dd MMM yyyy, hh:mm a",Locale.getDefault()).format(Date(checked)) else "Automatic update checks run once a week when internet is available.",11f,MUTED))
  c.addView(updatePanel)
  c.addView(button("↻  Check update"){
   val constraints=Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
   val request=OneTimeWorkRequestBuilder<VersionCheckWorker>().setConstraints(constraints).build()
   WorkManager.getInstance(applicationContext).enqueueUniqueWork("logantech_manual_version_check",ExistingWorkPolicy.REPLACE,request)
   Toast.makeText(this,"Checking for updates…",Toast.LENGTH_SHORT).show()
   android.os.Handler(mainLooper).postDelayed({show()},18000)
  })
  c.addView(View(this),LinearLayout.LayoutParams(1,dp(14)))
  c.addView(button("←  Back to Records"){tab=0;show()})
 }
 private fun showHowToDialog(){
  val scroll=ScrollView(this)
  val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(18),dp(8),dp(18),dp(8))}
  fun section(title:String,body:String){
   val card=panel()
   card.addView(text(title,17f,GOLD))
   card.addView(text(body,13f,MUTED))
   content.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(10)})
  }
  section("1. Add income or an expense","Open Records and tap + Add transaction. Enter a description, amount, choose Expense or Income, select a category, account and date, then save. The transaction type controls the calculation; the category is its label. You can tap a record to edit it or long-press to delete it.")
  section("2. What each category means","Food — groceries, meals, snacks and restaurants. Transport — fuel, public transport, taxi and travel. Shopping — clothes, electronics and personal purchases. Bills — utilities, rent and household payments. Health — medicines, appointments and medical costs. Entertainment — movies, games and leisure. Salary — salary or other income; make sure the transaction type is set to Income. Other — anything that does not fit elsewhere. Categories you create are custom labels; use them consistently. The app does not force a category to be income or expense: the Expense/Income selector decides that.")
  val custom=store.categories().filter{it !in listOf("Food","Transport","Shopping","Bills","Health","Entertainment","Salary","Other")}
  if(custom.isNotEmpty())section("Your custom categories",custom.joinToString("\n"){"• "+categoryIcon(it)+"  "+it+" — use this for the purpose you defined when creating it."})
  section("3. How totals are calculated","Total income = the sum of all saved transactions marked Income. Total expenses = the sum of all saved transactions marked Expense. Current total balance = the opening balances of all accounts + all income − all expenses. These headline totals cover all dates, not just the current month. A transaction is counted once, using its saved amount and type.")
  section("4. How records are arranged and counted","Records are ordered newest date first. If two transactions share a date, the most recently created one appears first. The transaction count is the number of saved transaction entries, including both income and expenses. Editing changes the existing entry; deleting removes it from totals and counts.")
  section("5. Analysis and pie chart","Choose Day, Week, Month or Year to filter the analysis period. Only Expense transactions inside that period are included. Spending is grouped by category, each category amount is the sum of its expense entries, and its percentage is category spending ÷ total spending × 100. Categories are arranged from highest spending to lowest. Tap a chart segment to view its transactions.")
  section("6. Budgets and accounts","A category budget compares that category's Expense transactions within the selected week, month or year against your budget amount. Account balance = that account's opening balance + its Income transactions − its Expense transactions. Moving or editing a transaction can therefore change the relevant account balance.")
  section("7. Bills and backups","Bills are reminders until you record a payment. Choosing Mark as paid creates an Expense transaction in the selected account and category; recurring bills then move to their next due date. Use Export & backup to save a PDF summary, CSV transaction list or full JSON backup. A full JSON backup includes transactions, categories, accounts, budgets and bills.")
  scroll.addView(content)
  AlertDialog.Builder(this).setTitle("How to use LoganTech").setView(scroll).setPositiveButton("Got it",null).showThemed()
 }
 private fun totals(list:List<Tx>,kind:String)=list.filter{it.kind==kind}.sumOf{it.amount}
 private fun records(c:LinearLayout){
  val data=store.all()
  val opening=store.accounts().sumOf{it.opening}
  val balance=opening+totals(data,"Income")-totals(data,"Expense")
  val now=Calendar.getInstance()
  val monthData=data.filter{t->try{val f=SimpleDateFormat("yyyy-MM-dd",Locale.US);val d=Calendar.getInstance().apply{time=f.parse(t.date)!!};d.get(Calendar.YEAR)==now.get(Calendar.YEAR)&&d.get(Calendar.MONTH)==now.get(Calendar.MONTH)}catch(_:Exception){false}}
  val monthIncome=totals(monthData,"Income")
  val monthExpense=totals(monthData,"Expense")
  val savings=monthIncome-monthExpense
  val savingsRate=if(monthIncome>0)(savings/monthIncome*100).toInt() else 0
  val hero=panel()
  val greeting=if(now.get(Calendar.HOUR_OF_DAY)<12)"GOOD MORNING" else if(now.get(Calendar.HOUR_OF_DAY)<17)"GOOD AFTERNOON" else "GOOD EVENING"
  hero.addView(text(greeting+"  •  "+SimpleDateFormat("EEE, dd MMM",Locale.getDefault()).format(Date()),11f,MUTED))
  hero.addView(text("Your total balance",13f,MUTED))
  hero.addView(text(money(balance),34f,GOLD).apply{typeface=Typeface.create("sans-serif-black",Typeface.BOLD)})
  val totalsRow=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
  totalsRow.addView(text("↗  "+money(totals(data,"Income"))+" income",13f,0xFF72D6A8.toInt()),LinearLayout.LayoutParams(0,-2,1f))
  totalsRow.addView(text("↘  "+money(totals(data,"Expense"))+" expense",13f,0xFFE58B7D.toInt()))
  hero.addView(totalsRow)
  c.addView(hero)
  val month=panel()
  month.addView(text("THIS MONTH",11f,MUTED))
  val monthRow=LinearLayout(this)
  monthRow.addView(LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(text("Income",12f,MUTED));addView(text(money(monthIncome),17f,0xFF72D6A8.toInt()))},LinearLayout.LayoutParams(0,-2,1f))
  monthRow.addView(LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(text("Spent",12f,MUTED));addView(text(money(monthExpense),17f,0xFFE58B7D.toInt()))},LinearLayout.LayoutParams(0,-2,1f))
  monthRow.addView(LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(text("Saved",12f,MUTED));addView(text(money(savings),17f,if(savings>=0)GOLD else 0xFFE58B7D.toInt()))},LinearLayout.LayoutParams(0,-2,1f))
  month.addView(monthRow)
  month.addView(text(if(monthIncome>0)"Savings rate  •  $savingsRate%" else "Add income to see your savings rate",11f,MUTED))
  c.addView(month)
  val budgets=store.budgets()
  val alerts=budgets.mapNotNull{b->val spent=data.filter{it.kind=="Expense"&&it.category==b.category&&inBudgetPeriod(it.date,b.period)}.sumOf{it.amount};val pct=if(b.amount>0)(spent/b.amount*100).toInt() else 0;if(pct>=80)"${b.category}: $pct% of budget used" else null}
  if(alerts.isNotEmpty()){
   val warning=panel()
   warning.addView(text("⚠  BUDGET WATCH",12f,0xFFFFB86B.toInt()))
   alerts.take(3).forEach{warning.addView(text(it,13f,0xFFFFC27A.toInt()))}
   c.addView(warning)
  }
  val actions=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(2),dp(4),dp(2),dp(4))}
  val entryRow=LinearLayout(this).apply{gravity=Gravity.CENTER}
  entryRow.addView(button("＋  Add transaction"){editTransaction(null,"Expense")},LinearLayout.LayoutParams(-1,dp(52)))
  actions.addView(entryRow)
  actions.addView(button("📤  Export & Backup"){exportDialog()},LinearLayout.LayoutParams(-1,dp(50)).apply{topMargin=dp(16)})
  c.addView(actions)
  val prefs=getSharedPreferences("mymoney_backup",MODE_PRIVATE)
  val last=prefs.getLong("last_backup_time",0L)
  val backupStatus=panel()
  backupStatus.addView(text("🔄 AUTOMATIC BACKUP",11f,MUTED))
  backupStatus.addView(text(if(last>0)"Last successful backup  •  "+SimpleDateFormat("dd MMM yyyy, hh:mm a",Locale.getDefault()).format(Date(last)) else "First automatic backup is scheduled; it runs about every 30 days.",13f,if(last>0)0xFF72D6A8.toInt() else MUTED))
  if(prefs.getString("backup_state","")=="retrying")backupStatus.addView(text("Backup will retry automatically. Your data remains on this device.",11f,0xFFFFB86B.toInt()))
  c.addView(backupStatus)
  c.addView(text("Recent transactions",19f,GOLD))
  val search=inputField().apply{hint="Search title, category, account or date";setSingleLine(true);textSize=14f;setTextColor(if(darkThemeActive)Color.WHITE else 0xFF172033.toInt());setHintTextColor(MUTED);setPadding(dp(14),dp(10),dp(14),dp(10))}
  c.addView(search)
  val listHost=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
  c.addView(listHost)
  renderTransactions(listHost,data,"")
  search.addTextChangedListener(object:android.text.TextWatcher{
   override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
   override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){renderTransactions(listHost,data,s?.toString().orEmpty())}
   override fun afterTextChanged(s:android.text.Editable?){}
  })
 }
 private fun renderTransactions(host:LinearLayout,data:List<Tx>,query:String){
  host.removeAllViews()
  val q=query.trim().lowercase(Locale.ROOT)
  val shown=if(q.isBlank())data else data.filter{t->listOf(t.title,t.category,t.account,t.date,t.kind,t.amount.toString()).any{v->v.lowercase(Locale.ROOT).contains(q)}}
  if(shown.isEmpty()){host.addView(text(if(q.isBlank())"No entries yet. Add your first income or expense." else "No transactions match “$query”.",13f,MUTED));return}
  val categoryIndexes=store.categories().withIndex().associate{it.value to it.index}
  shown.forEach{t->
   val p=panel()
   p.addView(text(categoryIcon(t.category)+"  "+t.title+"  •  "+t.category,15f,COLORS[(categoryIndexes[t.category]?:0)%COLORS.size]))
   p.addView(text(t.date+"  •  "+t.account+"     "+(if(t.kind=="Income")"+" else "−")+money(t.amount),13f,if(t.kind=="Income")0xFF72D6A8.toInt() else 0xFFE58B7D.toInt()))
   p.setOnClickListener{editTransaction(t)}
   p.setOnLongClickListener{AlertDialog.Builder(this).setMessage("Delete this transaction?").setPositiveButton("Delete"){_,_->store.remove(t.id);show()}.setNegativeButton("Cancel",null).showThemed();true}
   host.addView(p)
  }
 }
 private fun editTransaction(old:Tx?,defaultKind:String="Expense"){val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),0)}
  val title=inputField().apply{hint="Description";setText(old?.title?:"")}
  val amount=inputField().apply{hint="Amount";inputType=8194;setText(if(old==null)"" else old.amount.toString())}
  val kind=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Expense","Income"));setSelection(if((old?.kind?:defaultKind)=="Income")1 else 0)}
  val cats=store.categories().ifEmpty{listOf("Other")}; val cat=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,cats);setSelection(cats.indexOf(old?.category).coerceAtLeast(0))}
  val accs=store.accounts().map{it.name}.ifEmpty{listOf("Cash")}
  val account=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,accs);setSelection(accs.indexOf(old?.account).coerceAtLeast(0))}
  val date=inputField().apply{hint="Date (YYYY-MM-DD)";setText(old?.date?:dateNow())}
  box.addView(title);box.addView(amount);box.addView(kind);box.addView(cat);box.addView(account);box.addView(date)
  AlertDialog.Builder(this).setTitle(if(old==null)"New transaction" else "Edit transaction").setView(box).setPositiveButton("Save"){_,_->val a=amount.text.toString().toDoubleOrNull();val d=date.text.toString();if(a!=null&&a>0&&validDate(d)){store.save(Tx(old?.id?:0L,title.text.toString().ifBlank{cat.selectedItem.toString()},a,kind.selectedItem.toString(),cat.selectedItem.toString(),d,account.selectedItem.toString()));show()}else Toast.makeText(this,"Enter a valid amount and date (YYYY-MM-DD)",Toast.LENGTH_LONG).show()}.setNegativeButton("Cancel",null).showThemed()
 }
 private fun validDate(s:String):Boolean=try{val f=SimpleDateFormat("yyyy-MM-dd",Locale.US);f.isLenient=false;f.parse(s)!=null}catch(_:Exception){false}
 private fun matchesPeriod(date:String,selected:String,now:LocalDate=LocalDate.now()):Boolean=try{val d=LocalDate.parse(date);when(selected){"Day"->d==now;"Week"->d.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))==now.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));"Year"->d.year==now.year;else->d.year==now.year&&d.month==now.month}}catch(_:Exception){false}
 private fun filtered():List<Tx> = store.all().filter{matchesPeriod(it.date,period)}

 private fun billsPage(c:LinearLayout){
  val bills=store.bills()
  val categoryIndexes=store.categories().withIndex().associate{it.value to it.index};val today=LocalDate.now()
  val dated=bills.mapNotNull{b->try{b to ChronoUnit.DAYS.between(today,LocalDate.parse(b.dueDate))}catch(_:Exception){null}}
  val overdue=dated.count{it.second<0}
  val dueSoon=dated.count{it.second in 0L..7L}
  c.addView(text("🧾  Recurring payments & bills",22f,GOLD))
  c.addView(text("Track rent, utilities, subscriptions, loans and regular payments.",12f,MUTED))
  val stats=panel()
  val row=LinearLayout(this)
  row.addView(LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(text("OVERDUE",10f,MUTED));addView(text(overdue.toString(),23f,if(overdue>0)0xFFFF8585.toInt() else 0xFF72D6A8.toInt()))},LinearLayout.LayoutParams(0,-2,1f))
  row.addView(LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(text("DUE IN 7 DAYS",10f,MUTED));addView(text(dueSoon.toString(),23f,if(dueSoon>0)0xFFFFC27A.toInt() else 0xFF72D6A8.toInt()))},LinearLayout.LayoutParams(0,-2,1f))
  row.addView(LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;addView(text("ACTIVE BILLS",10f,MUTED));addView(text(bills.size.toString(),23f,GOLD))},LinearLayout.LayoutParams(0,-2,1f))
  stats.addView(row);c.addView(stats)
  c.addView(button("＋  Add a bill or recurring payment"){billDialog(null)})
  if(bills.isEmpty()){val empty=panel();empty.addView(text("🌱  No bills added yet",17f,GOLD));empty.addView(text("Add your first bill to get due-date tracking and payment reminders.",13f,MUTED));c.addView(empty);return}
  dated.sortedBy{it.second}.forEach{pair->
   val b=pair.first;val days=pair.second
   val status=when{days<0->"OVERDUE by "+(-days)+" day(s)";days==0L->"DUE TODAY";days<=3L->"DUE IN "+days+" day(s)";else->"Due in "+days+" days"}
   val color=if(days<0)0xFFFF8585.toInt() else if(days<=3L)0xFFFFC27A.toInt() else 0xFF72D6A8.toInt()
   val p=panel()
   p.addView(text(categoryIcon(b.category)+"  "+b.title,17f,COLORS[(categoryIndexes[b.category]?:0)%COLORS.size]))
   p.addView(text(money(b.amount)+"   •   "+b.frequency+"   •   "+b.category,13f,MUTED))
   p.addView(text("Due "+b.dueDate+"  •  "+status,12f,color))
   p.addView(text("Account: "+b.account,11f,MUTED))
   val actions=LinearLayout(this).apply{gravity=Gravity.CENTER_VERTICAL}
   actions.addView(button("✓ Mark paid"){markBillPaid(b)},LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(0,0,dp(4),0)})
   actions.addView(button("Edit"){billDialog(b)},LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(4),0,dp(4),0)})
   actions.addView(button("Delete"){AlertDialog.Builder(this@MainActivity).setMessage("Delete this bill reminder?").setPositiveButton("Delete"){_,_->store.deleteBill(b.id);show()}.setNegativeButton("Cancel",null).showThemed()},LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(4),0,0,0)})
   p.addView(actions);c.addView(p)
  }
 }
 private fun billDialog(old:Bill?){
  val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),0)}
  val title=inputField().apply{hint="Bill name (e.g. Electricity)";setText(old?.title?:"")}
  val amount=inputField().apply{hint="Amount (₹)";inputType=8194;setText(old?.amount?.toString()?:"")}
  val cats=store.categories().filter{it!="Salary"}.ifEmpty{listOf("Bills")}
  val category=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,cats);setSelection(cats.indexOf(old?.category?:"Bills").coerceAtLeast(0))}
  val due=inputField().apply{hint="Next due date (YYYY-MM-DD)";setText(old?.dueDate?:dateNow())}
  val frequency=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("One-time","Weekly","Monthly","Yearly"));setSelection(listOf("One-time","Weekly","Monthly","Yearly").indexOf(old?.frequency?:"Monthly").coerceAtLeast(0))}
  val accounts=store.accounts().map{it.name}.ifEmpty{listOf("Cash")}
  val account=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,accounts);setSelection(accounts.indexOf(old?.account?:"Cash").coerceAtLeast(0))}
  box.addView(title);box.addView(amount);box.addView(text("Category",12f,MUTED));box.addView(category);box.addView(due);box.addView(text("Repeat",12f,MUTED));box.addView(frequency);box.addView(text("Pay from",12f,MUTED));box.addView(account)
  AlertDialog.Builder(this).setTitle(if(old==null)"Add bill / payment" else "Edit bill").setView(box).setPositiveButton("Save"){_,_->
   val value=amount.text.toString().toDoubleOrNull();val date=due.text.toString()
   if(title.text.isNotBlank()&&value!=null&&value>0&&validDate(date)){store.saveBill(Bill(old?.id?:0L,title.text.toString().trim(),value,category.selectedItem.toString(),date,frequency.selectedItem.toString(),account.selectedItem.toString()));show()}
   else Toast.makeText(this,"Enter a bill name, valid amount and date (YYYY-MM-DD)",Toast.LENGTH_LONG).show()
  }.setNegativeButton("Cancel",null).showThemed()
 }
 private fun markBillPaid(b:Bill){
  try{
   store.save(Tx(0L,"Bill: "+b.title,b.amount,"Expense",b.category,dateNow(),b.account))
   if(b.frequency=="One-time")store.deleteBill(b.id) else{
    val today=LocalDate.now();var next=LocalDate.parse(b.dueDate)
    do{next=when(b.frequency){"Weekly"->next.plusWeeks(1);"Yearly"->next.plusYears(1);else->next.plusMonths(1)}}while(!next.isAfter(today))
    store.saveBill(b.copy(dueDate=next.toString()))
   }
   Toast.makeText(this,"Payment recorded as an expense",Toast.LENGTH_LONG).show();show()
  }catch(e:Exception){Toast.makeText(this,"Could not record payment: "+e.message,Toast.LENGTH_LONG).show()}
 }
 private fun analysis(c:LinearLayout){c.addView(text("📊  Spending insights",22f,GOLD));val r=LinearLayout(this);listOf("Day","Week","Month","Year").forEach{val b=button(it){period=it;show()};b.textSize=11f;r.addView(b,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(dp(2),0,dp(2),0)})};c.addView(r);val data=filtered().filter{it.kind=="Expense"};val total=data.sumOf{it.amount};val summary=panel();summary.addView(text("TOTAL SPENDING",11f,MUTED));summary.addView(text(money(total),29f,GOLD));summary.addView(text(period+" overview  •  "+data.size+" transactions",12f,MUTED));c.addView(summary);val grouped=data.groupBy{it.category}.mapValues{e->e.value.sumOf{it.amount}}.toList().sortedByDescending{it.second};if(grouped.isEmpty())c.addView(text("🌱  No expenses in this period yet. Add a transaction to see your chart."))else{val chart=PieView(this,grouped.toMap()){selected->val txs=data.filter{it.category==selected};AlertDialog.Builder(this).setTitle(categoryIcon(selected)+"  "+selected).setItems(txs.map{it.date+"  "+it.title+"  "+money(it.amount)}.toTypedArray(),null).setPositiveButton("Close",null).showThemed()};c.addView(chart,LinearLayout.LayoutParams(-1,dp(404)).apply{topMargin=-dp(144)}.also{chart.elevation=dp(80).toFloat();chart.translationZ=dp(8).toFloat()});c.addView(text("CATEGORY BREAKDOWN",12f,MUTED));grouped.forEachIndexed{i,e->val p=panel();setPanelOrientation(p,LinearLayout.HORIZONTAL);setPanelGravity(p,Gravity.CENTER_VERTICAL);p.addView(text(categoryIcon(e.first),23f));val details=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};details.addView(text(e.first,15f,COLORS[i%COLORS.size]));details.addView(text(((e.second/total)*100).toInt().toString()+"% of spending",11f,MUTED));p.addView(details,LinearLayout.LayoutParams(0,-2,1f));p.addView(text(money(e.second),14f,if(darkThemeActive)Color.WHITE else 0xFF172033.toInt()));p.setOnClickListener{chart.performClick()};c.addView(p)}}}
 private fun budgetsPage(c:LinearLayout){c.addView(text("Budgets",22f,GOLD));c.addView(button("+ Set / update budget"){budgetDialog(null)});val list=store.all();val categoryIndexes=store.categories().withIndex().associate{it.value to it.index};store.budgets().forEach{b->val spent=list.filter{it.kind=="Expense"&&it.category==b.category&&inBudgetPeriod(it.date,b.period)}.sumOf{it.amount};val pct=if(b.amount>0)(spent/b.amount*100).toInt() else 0;val p=panel();p.addView(text(categoryIcon(b.category)+"  "+b.category+" • "+b.period,17f,COLORS[(categoryIndexes[b.category]?:0)%COLORS.size]));p.addView(text(money(spent)+" spent of "+money(b.amount),14f));val bar=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progress=pct.coerceIn(0,100);progressTintList=android.content.res.ColorStateList.valueOf(if(pct>=100)0xFFE58B7D.toInt() else if(pct>=80)0xFFFFB86B.toInt() else GOLD)};p.addView(bar,LinearLayout.LayoutParams(-1,dp(12)));p.addView(text(if(pct>=100)"⚠ Budget exceeded" else if(pct>=80)"⚠ $pct% used • getting close" else "$pct% used",12f,if(pct>=100)0xFFE58B7D.toInt() else MUTED));p.setOnClickListener{budgetDialog(b)};p.setOnLongClickListener{AlertDialog.Builder(this).setMessage("Delete this budget?").setPositiveButton("Delete"){_,_->store.deleteBudget(b.id);show()}.setNegativeButton("Cancel",null).showThemed();true};c.addView(p)};if(store.budgets().isEmpty())c.addView(text("Create a category budget and track spending against it."))}
 private fun inBudgetPeriod(date:String,p:String):Boolean=matchesPeriod(date,p)
 private fun budgetDialog(old:Budget?){val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),0)};val cats=store.categories().filter{it!="Salary"}.ifEmpty{listOf("Other")};val cat=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,cats);setSelection(cats.indexOf(old?.category).coerceAtLeast(0))};val amount=inputField().apply{hint="Budget amount";inputType=8194;setText(old?.amount?.toString()?:"")};val period=Spinner(this).apply{adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,listOf("Month","Week","Year"));setSelection(listOf("Month","Week","Year").indexOf(old?.period?: "Month"))};box.addView(cat);box.addView(amount);box.addView(period);AlertDialog.Builder(this).setTitle("Category budget").setView(box).setPositiveButton("Save"){_,_->val v=amount.text.toString().toDoubleOrNull();if(v!=null&&v>0){store.saveBudget(old?.id?:0L,cat.selectedItem.toString(),v,period.selectedItem.toString());show()}else Toast.makeText(this,"Enter a valid budget",Toast.LENGTH_SHORT).show()}.setNegativeButton("Cancel",null).showThemed()}
 private fun accountsPage(c:LinearLayout){c.addView(text("Accounts",22f,GOLD));c.addView(button("+ Add account"){accountDialog(null)});val txByAccount=store.all().groupBy{it.account};store.accounts().forEach{a->val rows=txByAccount[a.name].orEmpty();val balance=a.opening+rows.filter{it.kind=="Income"}.sumOf{it.amount}-rows.filter{it.kind=="Expense"}.sumOf{it.amount};val p=panel();p.addView(text(categoryIcon(a.name)+"  "+a.name,17f,GOLD));p.addView(text("Current balance  "+money(balance),15f,GOLD));p.addView(text("Opening balance  "+money(a.opening),12f,MUTED));p.setOnClickListener{accountDialog(a)};p.setOnLongClickListener{if(a.name=="Cash"){Toast.makeText(this,"The default Cash account cannot be deleted",Toast.LENGTH_SHORT).show()}else AlertDialog.Builder(this).setMessage("Delete account? Existing transactions will remain but be assigned to Cash.").setPositiveButton("Delete"){_,_->store.all().filter{it.account==a.name}.forEach{store.save(it.copy(account="Cash"))};store.bills().filter{it.account==a.name}.forEach{store.saveBill(it.copy(account="Cash"))};store.deleteAccount(a.id);show()}.setNegativeButton("Cancel",null).showThemed();true};c.addView(p)}}
 private fun accountDialog(old:Account?){val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),0)};val name=inputField().apply{hint="Account name";setText(old?.name?:"")};val opening=inputField().apply{hint="Opening balance";inputType=8194;setText(old?.opening?.toString()?:"0")};box.addView(name);box.addView(opening);AlertDialog.Builder(this).setTitle(if(old==null)"New account" else "Edit account").setView(box).setPositiveButton("Save"){_,_->val v=opening.text.toString().toDoubleOrNull();if(name.text.isNotBlank()&&v!=null){store.saveAccount(old?.id?:0L,name.text.toString().trim(),v);show()}else Toast.makeText(this,"Enter account name and valid balance",Toast.LENGTH_SHORT).show()}.setNegativeButton("Cancel",null).showThemed()}
 private fun categoriesPage(c:LinearLayout){c.addView(text("Categories",22f,GOLD));c.addView(button("+ Add category"){val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(dp(20),dp(8),dp(20),0)};val e=inputField().apply{hint="Category name"};val emoji=inputField().apply{hint="Emoji icon (e.g. 🧘 🍕 🐶)";setSingleLine(true);textSize=22f};box.addView(e);box.addView(emoji);AlertDialog.Builder(this).setTitle("New category").setMessage("Choose an emoji to use across transaction lists, category lists and charts.").setView(box).setPositiveButton("Add"){_,_->if(e.text.isNotBlank()){store.addCategory(e.text.toString().trim(),emoji.text.toString().trim());show()}}.setNegativeButton("Cancel",null).showThemed()});val categoryNames=store.categories();categoryNames.forEachIndexed{index,n->val p=panel();setPanelOrientation(p,LinearLayout.HORIZONTAL);setPanelGravity(p,Gravity.CENTER_VERTICAL);p.addView(text(categoryIcon(n),24f));p.addView(text(n,16f,COLORS[index%COLORS.size]),LinearLayout.LayoutParams(0,-2,1f));p.addView(text("⋮",20f,MUTED));p.setOnLongClickListener{AlertDialog.Builder(this).setMessage("Delete category $n? Existing transactions keep this category label.").setPositiveButton("Delete"){_,_->store.deleteCategory(n);show()}.setNegativeButton("Cancel",null).showThemed();true};c.addView(p)}}

 private fun exportDialog(){
  val options=arrayOf("Export Excel-compatible spreadsheet (CSV)","Save PDF summary","Save CSV transaction report","Save FULL restore backup (JSON)","Import spreadsheet / backup","Import & export history","Share summary to Google Keep / Notes")
  AlertDialog.Builder(this).setTitle("Import & export").setItems(options){_,which->when(which){0->createExportFile("csv");1->createExportFile("pdf");2->createExportFile("csv");3->createExportFile("json");4->chooseBackupToRestore();5->{tab=7;show()};6->shareSummaryNote()}}.setNegativeButton("Cancel",null).showThemed()
 }
 private fun historyDir():File=File(filesDir,"transfer-history").apply{if(!exists())mkdirs()}
 private fun saveTransferCopy(action:String,format:String,bytes:ByteArray){
  val stamp=SimpleDateFormat("yyyyMMdd-HHmmss",Locale.US).format(Date())
  val file=File(historyDir(),"$stamp-$action.$format");file.writeBytes(bytes)
  val prefs=getSharedPreferences("logantech_transfer_history",MODE_PRIVATE)
  val items=JSONArray(prefs.getString("items","[]")?:"[]")
  items.put(JSONObject().put("name",file.name).put("action",action).put("format",format).put("time",System.currentTimeMillis()).put("size",bytes.size))
  prefs.edit().putString("items",items.toString()).apply()
 }
 private fun transferHistoryPage(c:LinearLayout){
  c.addView(text("IMPORT & EXPORT HISTORY",12f,MUTED))
  c.addView(text("Each completed import or export keeps a private safety copy in this app's local storage. No broad storage permission is needed.",13f,MUTED))
  val items=try{JSONArray(getSharedPreferences("logantech_transfer_history",MODE_PRIVATE).getString("items","[]")?:"[]")}catch(_:Exception){JSONArray()}
  for(i in items.length()-1 downTo 0){
   val o=items.optJSONObject(i)?:continue;val card=panel()
   card.addView(text(o.optString("action").uppercase(Locale.ROOT)+" • "+o.optString("format").uppercase(Locale.ROOT),15f,GOLD))
   card.addView(text(SimpleDateFormat("dd MMM yyyy, hh:mm a",Locale.getDefault()).format(Date(o.optLong("time")))+" • "+o.optLong("size")+" bytes",11f,MUTED))
   val file=File(historyDir(),o.optString("name"))
   card.addView(button("Restore this safety copy"){
    if(!file.exists())Toast.makeText(this,"Safety copy not found",Toast.LENGTH_LONG).show()
    else try{val raw=file.readText(Charsets.UTF_8);if(raw.trimStart().startsWith("{"))confirmRestore(raw) else confirmLegacyCsvRestore(raw)}catch(e:Exception){Toast.makeText(this,"Could not restore: "+e.message,Toast.LENGTH_LONG).show()}
   })
   c.addView(card)
  }
  if(items.length()==0)c.addView(text("No transfers recorded yet."))
  c.addView(button("← Back to Records"){tab=0;show()})
 }
 private fun chooseBackupToRestore(){
  val intent=Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type="*/*";addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
  try{startActivityForResult(intent,712)}catch(e:Exception){Toast.makeText(this,"Could not open file picker: "+e.message,Toast.LENGTH_LONG).show()}
 }
 private fun parseCsvRows(source:String):List<List<String>>{
  val rows=mutableListOf<List<String>>();var row=mutableListOf<String>();val field=StringBuilder();var quoted=false;var i=0
  while(i<source.length){val ch=source[i];when{
   quoted&&ch=='"'&&i+1<source.length&&source[i+1]=='"'->{field.append('"');i++}
   ch=='"'->{quoted=!quoted}
   ch==','&&!quoted->{row.add(field.toString());field.setLength(0)}
   (ch=='\n'||ch=='\r')&&!quoted->{row.add(field.toString());field.setLength(0);if(row.any{it.isNotBlank()})rows.add(row);row=mutableListOf();if(ch=='\r'&&i+1<source.length&&source[i+1]=='\n')i++}
   else->field.append(ch)
  };i++}
  if(field.isNotEmpty()||row.isNotEmpty()){row.add(field.toString());if(row.any{it.isNotBlank()})rows.add(row)}
  require(!quoted){"CSV backup contains an unfinished quoted field."}
  return rows
 }
 private fun confirmLegacyCsvRestore(csv:String){
  val rows=parseCsvRows(csv)
  require(rows.isNotEmpty()){"CSV backup is empty."}
  val headers=rows.first().map{it.trim().lowercase(Locale.ROOT)}
  fun col(vararg names:String):Int=names.firstNotNullOfOrNull{name->headers.indexOf(name).takeIf{it>=0}}?:-1
  val dateCol=col("date");val typeCol=col("type");val categoryCol=col("category");val titleCol=col("description","title");val amountCol=col("amount");val accountCol=col("account")
  require(listOf(dateCol,typeCol,categoryCol,titleCol,amountCol).all{it>=0}){"Unsupported CSV backup. Choose a LoganTech transaction CSV or a full JSON backup."}
  val restored=rows.drop(1).filter{it.any(String::isNotBlank)}.mapIndexed{index,r->
   fun value(i:Int)=r.getOrNull(i)?.trim().orEmpty()
   val date=value(dateCol);val kind=value(typeCol);val category=value(categoryCol);val title=value(titleCol);val amount=value(amountCol).replace(",","").toDoubleOrNull();val account=if(accountCol>=0)value(accountCol).ifBlank{"Cash"}else "Cash"
   require(kind=="Income"||kind=="Expense"){"Invalid type on CSV row "+(index+2)}
   require(amount!=null&&amount.isFinite()&&amount>0){"Invalid amount on CSV row "+(index+2)}
   LocalDate.parse(date)
   require(category.isNotBlank()&&title.isNotBlank()){"Missing details on CSV row "+(index+2)}
   Tx(0L,title,amount,kind,category,date,account)
  }
  AlertDialog.Builder(this).setTitle("Restore older CSV backup?")
   .setMessage("This CSV contains transactions only. It will replace the current transaction list and keep your existing accounts, budgets and bills. Missing accounts and categories will be added automatically. For a complete restore of all data, use a full JSON backup.")
   .setPositiveButton("Restore transactions"){_,_->
    try{store.restoreTransactions(restored);Toast.makeText(this,"Restored "+restored.size+" transactions from CSV.",Toast.LENGTH_LONG).show();show()}
    catch(e:Exception){Toast.makeText(this,"CSV restore failed: "+e.message,Toast.LENGTH_LONG).show()}
   }.setNegativeButton("Cancel",null).showThemed()
 }
 private fun confirmRestore(json:String){
  AlertDialog.Builder(this).setTitle("Restore backup?")
   .setMessage("This replaces current transactions, categories, accounts, budgets and bills. A safety copy of your current data will be saved inside the app first.")
   .setPositiveButton("Restore data"){_,_->
    try{
     val safety=File(filesDir,"LoganTech-pre-restore-"+System.currentTimeMillis()+".json")
     safety.writeText(store.createBackupJson(),Charsets.UTF_8)
     store.restoreBackupJson(json)
     Toast.makeText(this,"Backup restored. All screens and calculations have been refreshed.",Toast.LENGTH_LONG).show()
     show()
    }catch(e:Exception){Toast.makeText(this,"Restore failed: "+(e.message?: "Invalid backup"),Toast.LENGTH_LONG).show()}
   }.setNegativeButton("Cancel",null).showThemed()
 }
 private fun createExportFile(format:String){
  exportFormat=format
  val stamp=SimpleDateFormat("yyyyMMdd-HHmm",Locale.US).format(Date())
  val mime=when(format){"pdf"->"application/pdf";"json"->"application/json";else->"text/csv"}
  val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type=mime;putExtra(Intent.EXTRA_TITLE,"LoganTechExpenses-$stamp.$format")}
  startActivityForResult(intent,710)
 }
 override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
  super.onActivityResult(requestCode,resultCode,data)
  if(requestCode==710&&resultCode==Activity.RESULT_OK){val uri=data?.data?:return
   try{val bytes=when(exportFormat){"pdf"->buildSummaryPdf();"json"->store.createBackupJson().toByteArray(Charsets.UTF_8);else->buildExcelCsv().toByteArray(Charsets.UTF_8)};contentResolver.openOutputStream(uri)?.use{it.write(bytes)}?:throw java.io.IOException("Could not write selected file");saveTransferCopy("export",exportFormat,bytes);Toast.makeText(this,"Export saved with a safety copy in History",Toast.LENGTH_LONG).show()}
   catch(e:Exception){Toast.makeText(this,"Export failed: "+e.message,Toast.LENGTH_LONG).show()}
  }
  if(requestCode==712&&resultCode==Activity.RESULT_OK){val uri=data?.data?:return
   try{val bytes=contentResolver.openInputStream(uri)?.use{it.readBytes()}?:throw java.io.IOException("Could not read backup");val content=bytes.toString(Charsets.UTF_8);saveTransferCopy("import-source",if(content.trimStart().startsWith("{"))"json" else "csv",bytes);if(content.trimStart().startsWith("{"))confirmRestore(content) else confirmLegacyCsvRestore(content)}
   catch(e:Exception){Toast.makeText(this,"Could not read backup: "+e.message,Toast.LENGTH_LONG).show()}
  }
 }
 private fun summaryText():String{
  val tx=store.all();val income=totals(tx,"Income");val expense=totals(tx,"Expense");val opening=store.accounts().sumOf{it.opening};val out=StringBuilder()
  out.append("LOGANTECH EXPENSES TRACKER FINANCIAL SUMMARY\n")
  out.append("Generated: ").append(SimpleDateFormat("dd MMM yyyy, HH:mm",Locale.getDefault()).format(Date())).append("\n\n")
  out.append("Total balance: ").append(money(opening+income-expense)).append("\n")
  out.append("Total income: ").append(money(income)).append("\n")
  out.append("Total expenses: ").append(money(expense)).append("\n")
  out.append("Transactions: ").append(tx.size).append("\n\nCATEGORY SPENDING\n")
  tx.filter{it.kind=="Expense"}.groupBy{it.category}.mapValues{e->e.value.sumOf{it.amount}}.toList().sortedByDescending{it.second}.forEach{out.append(it.first).append(": ").append(money(it.second)).append("\n")}
  out.append("\nACCOUNT BALANCES\n")
  store.accounts().forEach{a->val rows=tx.filter{it.account==a.name};out.append(a.name).append(": ").append(money(a.opening+totals(rows,"Income")-totals(rows,"Expense"))).append("\n")}
  out.append("\nUPCOMING BILLS\n")
  store.bills().forEach{b->out.append(b.title).append(" | ").append(money(b.amount)).append(" | ").append(b.dueDate).append(" | ").append(b.frequency).append(" | ").append(b.account).append("\n")}
  out.append("\nTRANSACTIONS\n")
  tx.forEach{t->out.append(t.date).append(" | ").append(t.kind).append(" | ").append(t.category).append(" | ").append(t.title).append(" | ").append(money(t.amount)).append(" | ").append(t.account).append("\n")}
  return out.toString()
 }
 private fun buildExcelCsv():String{
  val out=StringBuilder("\uFEFFDate,Type,Category,Description,Amount,Account\n")
  store.all().forEach{t->val fields=listOf(t.date,t.kind,t.category,t.title,String.format(Locale.US,"%.2f",t.amount),t.account);out.append(fields.joinToString(","){ "\"" + it.replace("\"","\"\"") + "\"" }).append("\n")}
  val grouped=store.all().filter{it.kind=="Expense"}.groupBy{it.category}.mapValues{it.value.sumOf{t->t.amount}}.toList().sortedByDescending{it.second}
  val total=grouped.sumOf{it.second}
  out.append("\nCATEGORY PIE CHART DATA\nCategory,Total Expense,Share Percent\n")
  grouped.forEach{(name,value)->out.append("\"").append(name.replace("\"","\"\"")).append("\",").append(String.format(Locale.US,"%.2f",value)).append(",").append(if(total>0)String.format(Locale.US,"%.2f",value/total*100)else "0").append("\n")}
  out.append("\nIn Excel: select the Category and Total Expense table, then Insert > Pie Chart. Recreate the chart after editing the data.")
  return out.toString()
 }
 private fun buildTransactionsCsv():String{
  val out=StringBuilder("Date,Type,Category,Description,Amount,Account\n")
  store.all().forEach{t->val fields=listOf(t.date,t.kind,t.category,t.title,t.amount.toString(),t.account);out.append(fields.joinToString(","){ "\""+it.replace("\"","\"\"")+"\"" }).append("\n")}
  return out.toString()
 }
 private fun buildSummaryPdf():ByteArray{
  val lines=summaryText().split("\n");val doc=PdfDocument();val pageHeight=maxOf(842,lines.size*19+90)
  val page=doc.startPage(PdfDocument.PageInfo.Builder(595,pageHeight,1).create());val canvas=page.canvas;val p=Paint(Paint.ANTI_ALIAS_FLAG);canvas.drawColor(Color.WHITE);var y=48f
  lines.forEachIndexed{index,line->p.color=if(index==0)0xFF172033.toInt() else if(line.endsWith("SPENDING")||line.endsWith("BALANCES")||line=="TRANSACTIONS")0xFF176B87.toInt() else 0xFF263238.toInt();p.textSize=if(index==0)19f else 10.5f;p.typeface=if(index==0||line.endsWith("SPENDING")||line.endsWith("BALANCES")||line=="TRANSACTIONS")Typeface.DEFAULT_BOLD else Typeface.DEFAULT;canvas.drawText(line.take(95),36f,y,p);y+=if(index==0)30f else 17f}
  doc.finishPage(page);val stream=ByteArrayOutputStream();doc.writeTo(stream);doc.close();return stream.toByteArray()
 }
 private fun shareSummaryNote(){
  val intent=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_SUBJECT,"LoganTech Expenses Tracker financial summary");putExtra(Intent.EXTRA_TEXT,summaryText())}
  startActivity(Intent.createChooser(intent,"Save summary to Google Keep / Notes"))
 }

}
class PieView(ctx:android.content.Context,private val values:Map<String,Double>,private val onSelect:(String)->Unit):View(ctx){
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private val label=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=Typeface.create("sans-serif-medium",Typeface.BOLD)}
 private val density=resources.displayMetrics.density
 private var activeIndex=-1
 private var pointerX=0f
 private var pointerY=0f
 private var lensProgress=0f
 private var lensAnimator:ValueAnimator?=null
 private fun dp(v:Int)=(v*density).toInt()
 private fun entries()=values.entries.filter{it.value>0.0}
 private fun total()=entries().sumOf{it.value}
 private fun categoryAt(x:Float,y:Float):Int{
  val list=entries();if(list.isEmpty()||total()<=0.0)return -1
  val cx=width/2f;val cy=height/2f+dp(72).toFloat()
  val dx=x-cx;val dy=y-cy
  val distance=kotlin.math.sqrt(dx*dx+dy*dy)
  val maxR=minOf(width,dp(260))*0.49f
  if(distance>maxR)return -1
  var angle=Math.toDegrees(kotlin.math.atan2(dy.toDouble(),dx.toDouble())).toFloat()+90f
  if(angle<0)angle+=360f
  var accumulated=0f
  list.forEachIndexed{i,e->
   val sweep=(e.value/total()*360.0).toFloat()
   if(angle>=accumulated&&angle<accumulated+sweep)return i
   accumulated+=sweep
  }
  return -1
 }
 private fun animateLens(show:Boolean){
  lensAnimator?.cancel()
  val target=if(show)1f else 0f
  lensAnimator=ValueAnimator.ofFloat(lensProgress,target).apply{
   duration=if(show)210L else 140L
   addUpdateListener{lensProgress=it.animatedValue as Float;postInvalidateOnAnimation()}
   start()
  }
 }
 private fun wedgePath(cx:Float,cy:Float,outer:Float,inner:Float,start:Float,sweep:Float):Path{
  val path=Path();val outerRect=RectF(cx-outer,cy-outer,cx+outer,cy+outer);val innerRect=RectF(cx-inner,cy-inner,cx+inner,cy+inner)
  path.arcTo(outerRect,start,sweep,false)
  val end=Math.toRadians((start+sweep).toDouble())
  path.lineTo(cx+kotlin.math.cos(end).toFloat()*inner,cy+kotlin.math.sin(end).toFloat()*inner)
  path.arcTo(innerRect,start+sweep,-sweep,false);path.close();return path
 }
 private fun sectorPath(cx:Float,cy:Float,radius:Float,start:Float,sweep:Float):Path{
  val path=Path();val rect=RectF(cx-radius,cy-radius,cx+radius,cy+radius);path.moveTo(cx,cy);path.arcTo(rect,start,sweep,false);path.close();return path
 }
 override fun onDraw(canvas:Canvas){
  super.onDraw(canvas)
  val list=entries();val sum=total()
  if(list.isEmpty()||sum<=0.0||width<=0||height<=0)return
  val cx=width/2f;val cy=height/2f+dp(72).toFloat()
  val radius=minOf(width,dp(260))*0.47f;val ringOuter=radius;val ringInner=radius*0.76f
  val colors=COLORS
  var angle=-90f
  list.forEachIndexed{index,entry->
   val sweep=(entry.value/sum*360.0).toFloat().coerceAtMost(360f)
   val color=colors[index%colors.size]
   paint.style=Paint.Style.FILL
   paint.color=Color.argb(24,Color.red(color),Color.green(color),Color.blue(color))
   canvas.drawPath(sectorPath(cx,cy,ringInner,angle,sweep),paint)
   paint.color=color
   canvas.drawPath(wedgePath(cx,cy,ringOuter,ringInner,angle,sweep),paint)
   paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(2).toFloat();paint.color=Color.argb(235,255,255,255)
   val a0=Math.toRadians(angle.toDouble());val a1=Math.toRadians((angle+sweep).toDouble())
   canvas.drawLine(cx+kotlin.math.cos(a0).toFloat()*ringInner,cy+kotlin.math.sin(a0).toFloat()*ringInner,cx+kotlin.math.cos(a0).toFloat()*ringOuter,cy+kotlin.math.sin(a0).toFloat()*ringOuter,paint)
   canvas.drawLine(cx+kotlin.math.cos(a1).toFloat()*ringInner,cy+kotlin.math.sin(a1).toFloat()*ringInner,cx+kotlin.math.cos(a1).toFloat()*ringOuter,cy+kotlin.math.sin(a1).toFloat()*ringOuter,paint)
   paint.style=Paint.Style.FILL
   val mid=Math.toRadians((angle+sweep/2f).toDouble());val pr=(ringOuter+ringInner)/2f
   if(sweep>=25f){
    label.color=if(Color.luminance(color)>0.56f)0xFF172033.toInt() else Color.WHITE
    label.textSize=dp(10).toFloat()
    canvas.drawText(String.format(Locale.US,"%.0f%%",entry.value/sum*100.0),cx+kotlin.math.cos(mid).toFloat()*pr,cy+kotlin.math.sin(mid).toFloat()*pr+dp(3),label)
   }
   angle+=sweep
  }
  // Keep the centre clean: category labels are shown in the magnifying lens, never crammed into this hub.
  paint.style=Paint.Style.FILL;paint.color=PANEL;canvas.drawCircle(cx,cy,ringInner*0.27f,paint)
  paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(1).toFloat();paint.color=BORDER;canvas.drawCircle(cx,cy,ringInner*0.27f,paint);paint.style=Paint.Style.FILL
  label.color=TEXT_PRIMARY;label.textSize=dp(9).toFloat();canvas.drawText("TOTAL",cx,cy-dp(4),label)
  label.textSize=dp(12).toFloat();canvas.drawText("₹"+String.format(Locale("en","IN"),"%.0f",sum),cx,cy+dp(12),label)
  if(activeIndex in list.indices&&lensProgress>0f)drawMagnifier(canvas,list,activeIndex,cx,cy,ringInner)
 }
 private fun drawMagnifier(canvas:Canvas,list:List<Map.Entry<String,Double>>,index:Int,cx:Float,cy:Float,ringInner:Float){
  val entry=list[index];val color=COLORS[index%COLORS.size]
  val pct=entry.value/total()*100.0
  val lensR=dp(66).toFloat()*lensProgress
  val offset=dp(78).toFloat()
  val lx=pointerX.coerceIn(lensR+dp(5),width-lensR-dp(5))
  // Keep the lens above the finger. Near the top edge it clips instead of flipping below.
  val ly=(pointerY-offset).coerceIn(lensR+dp(4),height-lensR-dp(4))
  val save=canvas.save()
  paint.style=Paint.Style.FILL;paint.color=Color.argb(225,Color.red(PANEL),Color.green(PANEL),Color.blue(PANEL))
  paint.setShadowLayer(dp(12).toFloat(),0f,dp(4).toFloat(),0x99000000.toInt())
  canvas.drawCircle(lx,ly,lensR,paint);paint.clearShadowLayer()
  canvas.save();val clip=Path().apply{addCircle(lx,ly,lensR,Path.Direction.CW)};canvas.clipPath(clip)
  paint.color=Color.argb(55,Color.red(color),Color.green(color),Color.blue(color));canvas.drawCircle(lx,ly,lensR,paint)
  paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(7).toFloat();paint.strokeCap=Paint.Cap.ROUND;paint.color=color
  val arc=RectF(lx-lensR+dp(7),ly-lensR+dp(7),lx+lensR-dp(7),ly+lensR-dp(7))
  canvas.drawArc(arc,-90f,(pct/100.0*360.0).toFloat(),false,paint);paint.strokeCap=Paint.Cap.BUTT
  paint.style=Paint.Style.FILL
  label.color=TEXT_PRIMARY;label.textSize=dp(10).toFloat()
  canvas.drawText((index+1).toString().padStart(2,'0'),lx,ly-dp(23),label)
  label.textSize=dp(13).toFloat()
  val name=entry.key.trim().take(15)
  canvas.drawText(name,lx,ly-dp(5),label)
  label.textSize=dp(10).toFloat()
  canvas.drawText(String.format(Locale.US,"%.1f%%",pct),lx,ly+dp(12),label)
  canvas.drawText("₹"+String.format(Locale("en","IN"),"%.0f",entry.value),lx,ly+dp(27),label)
  canvas.restore()
  paint.style=Paint.Style.STROKE;paint.strokeWidth=dp(2).toFloat();paint.color=color
  canvas.drawCircle(lx,ly,lensR,paint);paint.style=Paint.Style.FILL
  canvas.restoreToCount(save)
 }
 private fun updatePointer(event:MotionEvent){
  pointerX=event.x;pointerY=event.y
  val next=categoryAt(pointerX,pointerY)
  if(next!=activeIndex){activeIndex=next;if(activeIndex>=0)animateLens(true)else animateLens(false)}
  else if(activeIndex>=0)invalidate()
 }
 override fun onTouchEvent(event:MotionEvent):Boolean{
  when(event.actionMasked){
   MotionEvent.ACTION_DOWN->{parent?.requestDisallowInterceptTouchEvent(true);updatePointer(event);return true}
   MotionEvent.ACTION_MOVE,MotionEvent.ACTION_HOVER_MOVE->{updatePointer(event);return true}
   MotionEvent.ACTION_UP->{
    updatePointer(event)
    if(activeIndex in entries().indices)onSelect(entries()[activeIndex].key)
    activeIndex=-1;animateLens(false);performClick();parent?.requestDisallowInterceptTouchEvent(false);return true
   }
   MotionEvent.ACTION_CANCEL->{activeIndex=-1;animateLens(false);parent?.requestDisallowInterceptTouchEvent(false);return true}
  }
  return true
 }
 override fun onHoverEvent(event:MotionEvent):Boolean{
  if(event.action==MotionEvent.ACTION_HOVER_MOVE){updatePointer(event);return true}
  if(event.action==MotionEvent.ACTION_HOVER_EXIT){activeIndex=-1;animateLens(false);return true}
  return super.onHoverEvent(event)
 }
 override fun performClick():Boolean{super.performClick();return true}
}

class VersionCheckWorker(context:android.content.Context,params:androidx.work.WorkerParameters):androidx.work.Worker(context,params){
 override fun doWork():androidx.work.ListenableWorker.Result{
  var connection:HttpURLConnection?=null
  return try{
   connection=(URL("https://api.github.com/repos/showlyshah/run-time-intelligence/releases/latest").openConnection() as HttpURLConnection).apply{
    requestMethod="GET";connectTimeout=15000;readTimeout=15000
    setRequestProperty("Accept","application/vnd.github+json")
    setRequestProperty("User-Agent","LoganTech-Expenses-Tracker-Android")
   }
   if(connection.responseCode!=200)return androidx.work.ListenableWorker.Result.retry()
   val release=JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use{it.readText()})
   val latest=release.optString("tag_name","").removePrefix("v").removePrefix("V").trim()
   if(latest.isBlank())return androidx.work.ListenableWorker.Result.retry()
   val assets=release.optJSONArray("assets")?:JSONArray()
   var apkUrl=""
   for(i in 0 until assets.length()){val asset=assets.optJSONObject(i)?:continue;val name=asset.optString("name","");if(name.endsWith(".apk",true)){apkUrl=asset.optString("browser_download_url","");if(apkUrl.isNotBlank())break}}
   val current=try{applicationContext.packageManager.getPackageInfo(applicationContext.packageName,0).versionName?:"0.0.0"}catch(_:Exception){"0.0.0"}
   val newer=compareVersions(latest,current)>0
   val prefs=applicationContext.getSharedPreferences("logantech_updates",0)
   val editor=prefs.edit().putBoolean("update_available",newer).putString("latest_version",latest).putString("release_notes",release.optString("body","").trim().take(450)).putLong("last_check_time",System.currentTimeMillis())
   if(newer&&apkUrl.isNotBlank()){
    val downloaded=prefs.getString("downloaded_version","")?:""
    if(downloaded!=latest){
     val request=DownloadManager.Request(android.net.Uri.parse(apkUrl))
      .setTitle("LoganTech Expenses Tracker v$latest")
      .setDescription("Downloading app update")
      .setMimeType("application/vnd.android.package-archive")
      .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
      .setAllowedOverMetered(true).setAllowedOverRoaming(false)
      .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS,"LoganTechExpenses-v$latest.apk")
     val manager=applicationContext.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager
     val id=manager.enqueue(request)
     editor.putLong("download_id",id).putString("downloaded_version",latest).putString("download_status","Download started. Find the APK in Downloads when complete.")
    }else editor.putString("download_status","This update has already been downloaded.")
   }else if(newer)editor.putString("download_status","Update found, but this release has no APK file attached.")
   else editor.putString("download_status","You're using the latest available version.")
   editor.apply()
   androidx.work.ListenableWorker.Result.success()
  }catch(_:Exception){androidx.work.ListenableWorker.Result.retry()}
  finally{connection?.disconnect()}
 }
 private fun compareVersions(a:String,b:String):Int{
  val left=a.split(Regex("[^0-9]+")).filter{it.isNotBlank()}.map{it.toIntOrNull()?:0}
  val right=b.split(Regex("[^0-9]+")).filter{it.isNotBlank()}.map{it.toIntOrNull()?:0}
  for(i in 0 until maxOf(left.size,right.size)){val x=left.getOrElse(i){0};val y=right.getOrElse(i){0};if(x!=y)return x.compareTo(y)}
  return 0
 }
}

class MonthlyBackupWorker(context:android.content.Context,params:androidx.work.WorkerParameters):androidx.work.Worker(context,params){
 override fun doWork():androidx.work.ListenableWorker.Result{
  return try{
   val store=Store(applicationContext);val tx=store.all();val stamp=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
   val csv=StringBuilder("Date,Type,Category,Description,Amount,Account\n")
   tx.forEach{t->val fields=listOf(t.date,t.kind,t.category,t.title,t.amount.toString(),t.account);csv.append(fields.joinToString(","){ "\""+it.replace("\"","\"\"")+"\"" }).append("\n")}
   val income=tx.filter{it.kind=="Income"}.sumOf{it.amount};val expense=tx.filter{it.kind=="Expense"}.sumOf{it.amount};val opening=store.accounts().sumOf{it.opening}
   val summary=buildString{
    append("LOGANTECH EXPENSES TRACKER MONTHLY BACKUP\nGenerated: ").append(stamp).append("\n")
    append("Total balance: ₹").append(String.format(Locale.US,"%.2f",opening+income-expense)).append("\n")
    append("Total income: ₹").append(String.format(Locale.US,"%.2f",income)).append("\n")
    append("Total expenses: ₹").append(String.format(Locale.US,"%.2f",expense)).append("\n")
    append("Transactions: ").append(tx.size).append("\n\nCATEGORY SPENDING\n")
    tx.filter{it.kind=="Expense"}.groupBy{it.category}.mapValues{e->e.value.sumOf{it.amount}}.toList().sortedByDescending{it.second}.forEach{append(it.first).append(": ₹").append(String.format(Locale.US,"%.2f",it.second)).append("\n")}
    append("\nTRANSACTIONS\n");tx.forEach{append(it.date).append(" | ").append(it.kind).append(" | ").append(it.category).append(" | ").append(it.title).append(" | ₹").append(it.amount).append(" | ").append(it.account).append("\n")}
   }
   saveBackup("LoganTechExpenses-$stamp.csv","text/csv",csv.toString().toByteArray(Charsets.UTF_8))
   saveBackup("LoganTechExpenses-$stamp-summary.txt","text/plain",summary.toByteArray(Charsets.UTF_8))
   saveBackup("LoganTechExpenses-$stamp-full-backup.json","application/json",store.createBackupJson().toByteArray(Charsets.UTF_8))
   val billCsv=StringBuilder("Bill,Amount,Category,Next Due Date,Frequency,Account\n")
   store.bills().forEach{b->billCsv.append(listOf(b.title,b.amount.toString(),b.category,b.dueDate,b.frequency,b.account).joinToString(","){ "\""+it.replace("\"","\"\"")+"\"" }).append("\n")}
   saveBackup("LoganTechExpenses-$stamp-bills.csv","text/csv",billCsv.toString().toByteArray(Charsets.UTF_8))
   applicationContext.getSharedPreferences("mymoney_backup",0).edit().putLong("last_backup_time",System.currentTimeMillis()).putString("backup_state","success").remove("backup_error").apply()
   androidx.work.ListenableWorker.Result.success()
  }catch(e:Exception){
   applicationContext.getSharedPreferences("mymoney_backup",0).edit().putString("backup_state","retrying").putString("backup_error",e.message?: "Backup failed").apply()
   androidx.work.ListenableWorker.Result.retry()
  }
 }
 private fun saveBackup(name:String,mime:String,bytes:ByteArray){
  if(android.os.Build.VERSION.SDK_INT>=29){
   val values=ContentValues().apply{put(MediaStore.MediaColumns.DISPLAY_NAME,name);put(MediaStore.MediaColumns.MIME_TYPE,mime);put(MediaStore.MediaColumns.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS+"/LoganTechExpensesBackups")}
   val uri=applicationContext.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values)?:throw java.io.IOException("Could not create backup file")
   applicationContext.contentResolver.openOutputStream(uri)?.use{it.write(bytes)}?:throw java.io.IOException("Could not write backup file")
  }else{
   val dir=java.io.File(applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS),"LoganTechExpensesBackups")
   if(!dir.exists()&&!dir.mkdirs())throw java.io.IOException("Could not create backup folder")
   java.io.File(dir,name).writeBytes(bytes)
  }
 }
}


class BillReminderWorker(context:android.content.Context,params:androidx.work.WorkerParameters):androidx.work.Worker(context,params){
 override fun doWork():androidx.work.ListenableWorker.Result{
  return try{
   val due=Store(applicationContext).bills().mapNotNull{b->try{b to ChronoUnit.DAYS.between(LocalDate.now(),LocalDate.parse(b.dueDate))}catch(_:Exception){null}}.filter{it.second<=3L}.sortedBy{it.second}
   if(due.isNotEmpty()){
    if(Build.VERSION.SDK_INT>=33&&applicationContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return androidx.work.ListenableWorker.Result.success()
    val manager=applicationContext.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel="logantech_bill_due"
    if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(NotificationChannel(channel,"Bill reminders",NotificationManager.IMPORTANCE_DEFAULT).apply{description="Upcoming and overdue bill reminders"})
    val lines=due.take(5).joinToString("\n"){pair->val b=pair.first;val days=pair.second;when{days<0->"Overdue: "+b.title+" (₹"+b.amount+")";days==0L->"Due today: "+b.title+" (₹"+b.amount+")";else->"Due in "+days+" days: "+b.title+" (₹"+b.amount+")"}}
    val intent=Intent(applicationContext,MainActivity::class.java).apply{flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP}
    val pending=PendingIntent.getActivity(applicationContext,712,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val notification=Notification.Builder(applicationContext,channel).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("LoganTech • Bill reminders").setContentText(due.size.toString()+" payment(s) need your attention").setStyle(Notification.BigTextStyle().bigText(lines)).setContentIntent(pending).setAutoCancel(true).build()
    manager.notify(712,notification)
   }
   androidx.work.ListenableWorker.Result.success()
  }catch(_:Exception){androidx.work.ListenableWorker.Result.retry()}
 }
}

/** Small vector-like text glyph drawable used by the Liquid Glass tab bar. */
private class TextGlyphDrawable(private val glyph:String):android.graphics.drawable.Drawable(){
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);textAlign=Paint.Align.CENTER}
 override fun draw(canvas:Canvas){
  val b=bounds
  paint.textSize=b.height()*0.72f
  val baseline=b.exactCenterY()-(paint.ascent()+paint.descent())/2f
  canvas.drawText(glyph,b.exactCenterX(),baseline,paint)
 }
 override fun setAlpha(alpha:Int){paint.alpha=alpha;invalidateSelf()}
 override fun setColorFilter(colorFilter:android.graphics.ColorFilter?){paint.colorFilter=colorFilter;invalidateSelf()}
 @Suppress("DEPRECATION") override fun getOpacity():Int=android.graphics.PixelFormat.TRANSLUCENT
 override fun getIntrinsicWidth():Int=dpIntrinsic(26)
 override fun getIntrinsicHeight():Int=dpIntrinsic(26)
 private fun dpIntrinsic(value:Int)= (value*1.0f).toInt()
}
