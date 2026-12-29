package app.newsinvest.pessoal

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Resumos guardados no celular e a busca do resumo novo, que chega cifrado. */
object Dados {
    val VOZES = listOf("cadu", "faber")
    val VERSOES = listOf("curta", "completa")
    private const val GUARDAR = 10
    private const val COM_AUDIO = 3

    private fun pasta(c: Context, n: String) = File(c.filesDir, n).apply { mkdirs() }
    private fun arquivos(c: Context) = pasta(c, "resumos").listFiles { f -> f.extension == "json" }.orEmpty().sortedByDescending { it.nameWithoutExtension.toLong() }

    fun ultimo(c: Context): JSONObject? = arquivos(c).firstOrNull()?.let { JSONObject(it.readText()) }

    fun audio(c: Context, at: Long, versao: String, voz: String) = File(pasta(c, "audio"), "r$at-$versao-$voz.wav")

    /** Caminho usado pela página (audio/r123-curta-cadu.mp3) para o arquivo no celular. */
    fun arquivo(c: Context, src: String): File? {
        val m = Regex("^audio/(r\\d+-(?:curta|completa)-(?:cadu|faber))\\.mp3$").find(src) ?: return null
        return File(pasta(c, "audio"), m.groupValues[1] + ".wav").takeIf { it.exists() }
    }

    fun paraPagina(c: Context): String {
        val rs = arquivos(c).take(GUARDAR).map { JSONObject(it.readText()) }
        val briefs = JSONArray()
        for (r in rs) {
            val b = r.getJSONObject("brief")
            val at = b.getLong("at")
            val a = JSONObject()
            for (v in VERSOES) for (z in VOZES) {
                val m = File(audio(c, at, v, z).path + ".json")
                if (audio(c, at, v, z).exists() && m.exists()) a.put("$v-$z", JSONObject(m.readText()).put("src", "audio/r$at-$v-$z.mp3"))
            }
            briefs.put(b.put("audio", a).put("textos", r.getJSONObject("textos")))
        }
        return JSONObject().put("assets", rs.firstOrNull()?.optJSONArray("assets") ?: JSONArray()).put("briefs", briefs).toString()
    }

    /** Devolve true se chegou um resumo que ainda não estava no celular. */
    @Synchronized
    fun buscar(c: Context): Boolean {
        val con = URL(BuildConfig.URL).openConnection() as HttpURLConnection
        con.connectTimeout = 15000
        con.readTimeout = 20000
        con.useCaches = false
        con.setRequestProperty("Authorization", "Bearer " + BuildConfig.TOKEN)
        val cifrado = try {
            if (con.responseCode == 204) return false
            if (con.responseCode != 200) throw IOException("resposta ${con.responseCode}")
            con.inputStream.use { it.readBytes() }
        } finally {
            con.disconnect()
        }
        val texto = abrir(cifrado)
        val at = JSONObject(texto).getJSONObject("brief").getLong("at")
        val f = File(pasta(c, "resumos"), "$at.json")
        val novo = !f.exists()
        val tmp = File(pasta(c, "resumos"), "novo.tmp")
        tmp.writeText(texto)
        if (!tmp.renameTo(f)) throw IOException("não gravou")
        limpar(c)
        return novo
    }

    /** Formato: 12 bytes de nonce + AES-256-GCM(gzip(json)). */
    fun abrir(b: ByteArray): String {
        val chave = BuildConfig.CHAVE.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val x = Cipher.getInstance("AES/GCM/NoPadding")
        x.init(Cipher.DECRYPT_MODE, SecretKeySpec(chave, "AES"), GCMParameterSpec(128, b, 0, 12))
        return GZIPInputStream(ByteArrayInputStream(x.doFinal(b, 12, b.size - 12))).use { it.readBytes().toString(Charsets.UTF_8) }
    }

    private fun limpar(c: Context) {
        val l = arquivos(c)
        l.drop(GUARDAR).forEach { it.delete() }
        val com = l.take(COM_AUDIO).map { "r" + it.nameWithoutExtension + "-" }
        pasta(c, "audio").listFiles().orEmpty().filter { f -> com.none { f.name.startsWith(it) } }.forEach { it.delete() }
    }
}
