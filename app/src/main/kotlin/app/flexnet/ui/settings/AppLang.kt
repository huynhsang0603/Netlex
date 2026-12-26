package app.flexnet.ui.settings

import android.content.Context
import androidx.compose.runtime.*

object AppLang {
    var code by mutableStateOf("vi")
    fun init(ctx: Context) { code = ctx.getSharedPreferences("lang_pref", 0).getString("c", "vi") ?: "vi" }
    fun set(ctx: Context, c: String) { code = c; ctx.getSharedPreferences("lang_pref", 0).edit().putString("c", c).apply() }
}
fun t(en: String): String = if (AppLang.code == "vi") viMap[en] ?: en else en

