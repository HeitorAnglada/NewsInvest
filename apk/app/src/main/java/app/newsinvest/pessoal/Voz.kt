package app.newsinvest.pessoal

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlin.math.abs
import kotlin.math.max

/** Gera o áudio no próprio celular, com as vozes Piper Cadu e Faber (CC0). O texto já chega em fonemas numerados. */
class Voz(c: Context, voz: String) : AutoCloseable {
    private val amb = OrtEnvironment.getEnvironment()
    private val sessao = OrtSession.SessionOptions().use { o ->
        o.setIntraOpNumThreads(4)
        amb.createSession(c.assets.open("vozes/$voz.onnx").use { it.readBytes() }, o)
    }

    private fun falar(ids: LongArray): FloatArray =
        OnnxTensor.createTensor(amb, LongBuffer.wrap(ids), longArrayOf(1, ids.size.toLong())).use { a ->
            OnnxTensor.createTensor(amb, LongBuffer.wrap(longArrayOf(ids.size.toLong())), longArrayOf(1)).use { n ->
                OnnxTensor.createTensor(amb, FloatBuffer.wrap(floatArrayOf(.667f, 1.05f, .8f)), longArrayOf(3)).use { e ->
                    sessao.run(mapOf("input" to a, "input_lengths" to n, "scales" to e)).use { r ->
                        val b = (r[0] as OnnxTensor).floatBuffer
                        FloatArray(b.remaining()).also { b.get(it) }
                    }
                }
            }
        }

    /** paragrafos: lista de parágrafos, cada um com suas frases em fonemas. Grava o áudio e, ao lado, um .json com a
     *  duração e o início de cada parágrafo. Devolve false se foi interrompido. */
    fun gravar(paragrafos: JSONArray, saida: File, parar: () -> Boolean): Boolean {
        val tmp = File(saida.path + ".tmp")
        tmp.delete()
        var bytes = 0
        val marcas = JSONArray()
        RandomAccessFile(tmp, "rw").use { o ->
            o.write(ByteArray(44))
            for (p in 0 until paragrafos.length()) {
                val frases = paragrafos.getJSONArray(p)
                marcas.put(bytes / (HZ * 2.0))
                for (f in 0 until frases.length()) {
                    if (parar()) { tmp.delete(); return false }
                    val ids = frases.getJSONArray(f).let { l -> LongArray(l.length()) { l.getLong(it) } }
                    val s = falar(ids)
                    val ganho = .85f / max(.2f, s.maxOfOrNull { abs(it) } ?: 1f)
                    val b = ByteBuffer.allocate((s.size + HZ / 4) * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (x in s) b.putShort((x * ganho * 32767).toInt().coerceIn(-32768, 32767).toShort())
                    o.write(b.array()); bytes += b.capacity()
                }
                val pausa = ByteArray(HZ * 2 / 5 * 2)
                o.write(pausa); bytes += pausa.size
            }
            val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            h.put("RIFF".toByteArray()).putInt(36 + bytes).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
                .putInt(HZ).putInt(HZ * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(bytes)
            o.seek(0); o.write(h.array())
        }
        File(saida.path + ".json").writeText(JSONObject().put("dur", bytes / (HZ * 2.0)).put("marcas", marcas).toString())
        return tmp.renameTo(saida)
    }

    override fun close() = sessao.close()

    private companion object { const val HZ = 22050 }
}
