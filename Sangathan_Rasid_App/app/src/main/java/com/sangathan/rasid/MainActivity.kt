package com.sangathan.rasid

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.*
import androidx.core.content.FileProvider
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class MainActivity : Activity() {
    lateinit var root: LinearLayout
    var auth = false
    val OR = 0xFFE8730C.toInt()
    val TX = 0xFF2B2118.toInt()
    val TEXT = InputType.TYPE_CLASS_TEXT
    val NUM = InputType.TYPE_CLASS_NUMBER

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = mutableListOf("android.permission.RECEIVE_SMS", "android.permission.READ_SMS")
        if (Build.VERSION.SDK_INT >= 33) p.add("android.permission.POST_NOTIFICATIONS")
        requestPermissions(p.toTypedArray(), 1)
        val sv = ScrollView(this); sv.setBackgroundColor(0xFFFFFAF0.toInt())
        root = LinearLayout(this); root.orientation = LinearLayout.VERTICAL; root.setPadding(36, 48, 36, 48)
        sv.addView(root); setContentView(sv); start()
    }

    override fun onResume() { super.onResume(); if (auth) home() }

    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    fun <T : View> a(v: T): T { root.addView(v); return v }
    fun tv(s: String, sz: Float = 15f, bold: Boolean = false, c: Int = TX): TextView = a(TextView(this)).apply {
        text = s; textSize = sz; setTextColor(c); setPadding(0, 8, 0, 8)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }
    fun et(h: String, v: String = "", t: Int = TEXT): EditText = a(EditText(this)).apply { hint = h; setText(v); inputType = t }
    fun bt(s: String, f: () -> Unit): Button = a(Button(this)).apply { text = s; isAllCaps = false; setOnClickListener { f() } }

    fun head() {
        val iv = a(ImageView(this)); iv.setImageResource(R.drawable.logo); iv.layoutParams = LinearLayout.LayoutParams(-1, 260)
        tv(St.get(this, "name", St.NAME), 17f, true, OR).gravity = 1
        tv(St.get(this, "addr", St.ADDR), 11f, false, 0xFF7A6A58.toInt()).gravity = 1
    }

    fun start() { root.removeAllViews(); if (St.get(this, "adm", "") == "") reg() else login() }

    fun reg() {
        root.removeAllViews(); head(); tv("एडमिन पंजीकरण (पहली बार)", 17f, true)
        val m = et("मोबाइल नंबर (10 अंक)", "", NUM)
        val p = et("PIN (4 अंक)", "", NUM or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        bt("पंजीकरण करें") {
            if (m.text.length != 10 || p.text.length != 4) { toast("10 अंक मोबाइल और 4 अंक PIN डालें"); return@bt }
            St.put(this, "adm", m.text.toString()); St.put(this, "pin", p.text.toString()); auth = true; home()
        }
    }

    fun login() {
        root.removeAllViews(); head(); tv("एडमिन लॉगिन", 17f, true)
        val m = et("मोबाइल नंबर", "", NUM)
        val p = et("PIN", "", NUM or InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        bt("लॉगिन") {
            if (m.text.toString() == St.get(this, "adm", "") && p.text.toString() == St.get(this, "pin", "")) { auth = true; home() }
            else toast("गलत मोबाइल या PIN")
        }
    }

    fun home() {
        root.removeAllViews(); head()
        val l = St.list(this); val tot = l.sumOf { it.getDouble("am") }
        bt("+ नई रसीद (हाथ से)") { edit(null) }
        bt("Excel बनाकर भेजें") { sendXlsx() }
        bt("सेटिंग") { settings() }
        tv("कुल रसीदें: ${l.size}    कुल योग: ₹${St.fmt(tot)}", 16f, true)
        l.forEach { r ->
            val nm = r.getString("n").ifEmpty { "(नाम भरें)" }
            val s = "${r.getString("no")} • $nm • ₹${St.fmt(r.getDouble("am"))}\n${r.getString("ti")}${if (r.getBoolean("sent")) "  ✔ भेजी" else ""}"
            bt(s) { edit(r) }.gravity = 8388611
        }
        bt("लॉगआउट") { auth = false; start() }
    }

    fun edit(r: JSONObject?) {
        root.removeAllViews(); tv(r?.getString("no") ?: "नई रसीद", 18f, true)
        val n = et("नाम", r?.getString("n") ?: "", TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        val ad = et("पता", r?.optString("ad") ?: "", TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE)
        val mo = et("मोबाइल नंबर (10 अंक)", r?.getString("mo") ?: "", NUM)
        val am = et("राशि (₹)", r?.getDouble("am")?.toLong()?.toString() ?: "", NUM)
        val t = et("ट्रांजैक्शन नंबर", r?.getString("t") ?: "")
        fun save(): JSONObject? {
            val x = am.text.toString().toDoubleOrNull()
            if (x == null || x <= 0) { toast("राशि डालें"); return null }
            val nm = n.text.toString().trim(); val m = mo.text.toString().trim(); val tt = t.text.toString().trim(); val adr = ad.text.toString().trim()
            if (r == null) {
                val o = St.add(this, x, tt, nm, m, adr)
                if (o == null) toast("यह ट्रांजैक्शन नंबर पहले से है")
                return o
            }
            val l = St.list(this); val o = l.first { it.getString("no") == r.getString("no") }
            o.put("n", nm); o.put("ad", adr); o.put("mo", m); o.put("t", tt); o.put("am", x); o.put("ti", St.title(this, x))
            St.save(this, l); return o
        }
        bt("सेव करें") { if (save() != null) home() }
        bt("WhatsApp पर भेजें") {
            val o = save() ?: return@bt
            val m = o.getString("mo")
            if (m.length != 10) { toast("10 अंक का मोबाइल नंबर भरें"); return@bt }
            St.mark(this, o.getString("no"))
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/91$m?text=" + Uri.encode(St.msg(this, o)))))
        }
        bt("वापस") { home() }
    }

    fun settings() {
        root.removeAllViews(); tv("सेटिंग", 18f, true)
        val multi = TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        val n = et("संगठन का नाम", St.get(this, "name", St.NAME), multi)
        val ad = et("पता", St.get(this, "addr", St.ADDR), multi)
        tv("पद (हर लाइन में: राशि=पद)", 13f)
        val ti = et("पद", St.get(this, "tiers", St.TIERS), multi)
        bt("सेव करें") {
            St.put(this, "name", n.text.toString()); St.put(this, "addr", ad.text.toString()); St.put(this, "tiers", ti.text.toString()); home()
        }
        bt("वापस") { home() }
    }

    fun sendXlsx() {
        val l = St.list(this).reversed()
        if (l.isEmpty()) { toast("कोई रसीद नहीं"); return }
        fun x(v: String) = v.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        fun s(v: String) = "<c t=\"inlineStr\"><is><t>${x(v)}</t></is></c>"
        fun d(v: Double) = "<c><v>$v</v></c>"
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?><worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\"><sheetData>")
        sb.append("<row>" + listOf("क्र.", "रसीद नंबर", "दिनांक", "नाम", "पता", "मोबाइल", "ट्रांजैक्शन नं.", "पद", "राशि (₹)").joinToString("") { s(it) } + "</row>")
        l.forEachIndexed { i, r ->
            sb.append("<row>" + d((i + 1).toDouble()) + s(r.getString("no")) + s(r.getString("d")) + s(r.getString("n")) + s(r.optString("ad")) + s(r.getString("mo")) +
                s(r.getString("t")) + s(r.getString("ti")) + d(r.getDouble("am")) + "</row>")
        }
        val last = l.size + 1; val tot = l.sumOf { it.getDouble("am") }
        sb.append("<row>" + s("") + s("") + s("") + s("") + s("") + s("") + s("") + s("कुल योग") + "<c><f>SUM(I2:I$last)</f><v>$tot</v></c></row></sheetData></worksheet>")
        val f = File(cacheDir, "receipts.xlsx")
        val ns = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
        val rel = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
        ZipOutputStream(FileOutputStream(f)).use { z ->
            fun e(nm: String, c: String) { z.putNextEntry(ZipEntry(nm)); z.write(c.toByteArray()); z.closeEntry() }
            val h = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
            e("[Content_Types].xml", h + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\"><Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/><Default Extension=\"xml\" ContentType=\"application/xml\"/><Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/><Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/></Types>")
            e("_rels/.rels", h + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"$rel/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>")
            e("xl/workbook.xml", h + "<workbook xmlns=\"$ns\" xmlns:r=\"$rel\"><sheets><sheet name=\"Receipts\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>")
            e("xl/_rels/workbook.xml.rels", h + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\"><Relationship Id=\"rId1\" Type=\"$rel/worksheet\" Target=\"worksheets/sheet1.xml\"/></Relationships>")
            e("xl/worksheets/sheet1.xml", sb.toString())
        }
        val u = FileProvider.getUriForFile(this, "$packageName.fp", f)
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(Intent.EXTRA_STREAM, u); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }, "Excel भेजें"))
    }
}
