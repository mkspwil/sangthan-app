package com.sangathan.rasid

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object St {
    const val NAME = "श्री वैष्णव ब्राह्मण (च.स.) जन जागरण समिति (रजि) भारत (राष्ट्रीय संगठन)"
    const val ADDR = "रजिस्ट्रेशन कार्यालय: ई-23 आदर्श नगर, अर्जुन नगर आगरा (यू.पी.) 282001, 7599166555\nप्रमुख कार्यालय: सी-12 तिरुपति नगर, हिण्डौन सिटी, करौली (राज.) 322230, 9413146277\nसंचालित कार्यालय: हाउस नं 12/433 दिल्ली सहारनपुर रोड बड़ौत, बागपत (यू.पी.) 250611, 7409947802"
    const val TIERS = "100=सामान्य सदस्य\n500=पारिवारिक सदस्य\n1100=जनपद के पदाधिकारी / सदस्य\n2100=प्रदेश के पदाधिकारी / जनपद अध्यक्ष-उपाध्यक्ष\n5100=केंद्रीय कार्यकारिणी सदस्य / प्रदेश अध्यक्ष-उपाध्यक्ष"

    fun get(c: Context, k: String, d: String): String = c.getSharedPreferences("a", 0).getString(k, d) ?: d
    fun put(c: Context, k: String, v: String) { c.getSharedPreferences("a", 0).edit().putString(k, v).apply() }
    fun list(c: Context): MutableList<JSONObject> {
        val a = JSONArray(get(c, "r", "[]"))
        return MutableList(a.length()) { a.getJSONObject(it) }
    }
    fun save(c: Context, l: List<JSONObject>) { put(c, "r", JSONArray(l).toString()) }

    fun title(c: Context, a: Double): String {
        var t = "—"
        get(c, "tiers", TIERS).lines().mapNotNull {
            val p = it.split("=", limit = 2)
            val m = p[0].trim().toDoubleOrNull()
            if (p.size == 2 && m != null) Pair(m, p[1].trim()) else null
        }.sortedBy { it.first }.forEach { if (a >= it.first) t = it.second }
        return t
    }

    @Synchronized
    fun add(c: Context, am: Double, t: String, n: String, mo: String, ad: String = ""): JSONObject? {
        val l = list(c)
        if (t.isNotEmpty() && l.any { it.getString("t") == t }) return null
        val k = get(c, "next", "1").toInt()
        put(c, "next", (k + 1).toString())
        val r = JSONObject().put("no", "RCPT-%04d".format(k)).put("n", n).put("t", t).put("mo", mo).put("ad", ad).put("am", am)
            .put("d", SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date())).put("ti", title(c, am)).put("sent", false)
        l.add(0, r); save(c, l)
        return r
    }

    fun mark(c: Context, no: String) {
        val l = list(c)
        l.firstOrNull { it.getString("no") == no }?.put("sent", true)
        save(c, l)
    }

    fun fmt(d: Double): String = String.format(Locale.US, "%,.0f", d)

    fun msg(c: Context, r: JSONObject): String =
        "*${get(c, "name", NAME)}*\n${get(c, "addr", ADDR)}\n\nरसीद नं: ${r.getString("no")}\nदिनांक: ${r.getString("d")}\nनाम: ${r.getString("n")}\n${if (r.optString("ad").isEmpty()) "" else "पता: " + r.optString("ad") + "\n"}ट्रांजैक्शन नं: ${r.getString("t")}\nराशि: ₹${fmt(r.getDouble("am"))}\nपद: ${r.getString("ti")}\n\nसहयोग के लिए धन्यवाद 🙏"
}
