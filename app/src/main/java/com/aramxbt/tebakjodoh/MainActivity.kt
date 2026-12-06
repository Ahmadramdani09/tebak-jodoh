package com.aramxbt.tebakjodoh

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.security.MessageDigest

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val inputNama1 = findViewById<EditText>(R.id.inputNama1)
        val inputNama2 = findViewById<EditText>(R.id.inputNama2)
        val btnHitung = findViewById<Button>(R.id.btnHitung)
        val layoutHasil = findViewById<LinearLayout>(R.id.layoutHasil)
        val txtPasangan = findViewById<TextView>(R.id.txtPasangan)
        val txtPersen = findViewById<TextView>(R.id.txtPersen)
        val progressCinta = findViewById<ProgressBar>(R.id.progressCinta)
        val txtHati = findViewById<TextView>(R.id.txtHati)
        val txtJudul = findViewById<TextView>(R.id.txtJudul)
        val txtRamalan = findViewById<TextView>(R.id.txtRamalan)

        btnHitung.setOnClickListener {
            val nama1 = inputNama1.text.toString().trim()
            val nama2 = inputNama2.text.toString().trim()

            var valid = true
            if (nama1.isEmpty()) {
                inputNama1.error = "Isi dulu nama kamu ya"
                valid = false
            }
            if (nama2.isEmpty()) {
                inputNama2.error = "Isi dulu nama pasangan / gebetan kamu"
                valid = false
            }
            if (!valid) return@setOnClickListener

            val persen = hitungKecocokan(nama1, nama2)
            val (judul, ramalan) = bacaanUntuk(persen, nama1, nama2)

            txtPasangan.text = "$nama1  +  $nama2"
            txtPersen.text = "$persen%"
            progressCinta.progress = persen
            txtHati.text = barisanHati(persen)
            txtJudul.text = judul
            txtRamalan.text = ramalan
            layoutHasil.visibility = View.VISIBLE
        }
    }

    /**
     * Deterministic match score: normalize both names, sort the pair so the
     * order never matters, SHA-256 the combined string, map into 35..99.
     * The same pair of names always produces the same result.
     */
    private fun hitungKecocokan(nama1: String, nama2: String): Int {
        fun normalisasi(nama: String): String =
            nama.lowercase().trim().replace(Regex("\\s+"), "")

        val pasangan = listOf(normalisasi(nama1), normalisasi(nama2)).sorted()
        val gabungan = pasangan[0] + "|" + pasangan[1]

        val digest = MessageDigest.getInstance("SHA-256")
            .digest(gabungan.toByteArray(Charsets.UTF_8))

        var nilai = 0L
        for (i in 0 until 4) {
            nilai = (nilai shl 8) or (digest[i].toLong() and 0xFF)
        }
        val rentang = 99 - 35 + 1 // 65 possible values
        return 35 + (kotlin.math.abs(nilai) % rentang).toInt()
    }

    /** Row of 10 hearts, filled according to the score. */
    private fun barisanHati(persen: Int): String {
        val penuh = (persen / 10.0).let { kotlin.math.round(it).toInt() }.coerceIn(0, 10)
        val sb = StringBuilder()
        for (i in 1..10) {
            sb.append(if (i <= penuh) "\u2665" else "\u2661")
        }
        return sb.toString()
    }

    private fun bacaanUntuk(persen: Int, nama1: String, nama2: String): Pair<String, String> {
        return when {
            persen >= 85 -> "Jodoh Sejati" to
                "Wah, $nama1 dan $nama2 ini pasangan langka. Cara kalian saling memahami itu alami, seperti memang sudah ditakdirkan bertemu. Tetap jaga rasa saling percaya, karena kombinasi sekuat ini sayang kalau rusak hanya karena gengsi. Kalau belum resmi, ini sinyal keras dari semesta: maju terus, jangan ragu!"
            persen >= 70 -> "Cocok Banget" to
                "$nama1 dan $nama2 punya kecocokan yang kuat. Obrolan nyambung, selera humor sejalan, dan beda pendapat pun jarang jadi besar. Paling-paling sesekali ada gesekan kecil soal hal sepele, misalnya soal mau makan di mana. Sisanya? Tinggal keberanian untuk melangkah lebih jauh."
            persen >= 55 -> "Lumayan Serasi" to
                "Kecocokan $nama1 dan $nama2 ada di jalur yang menjanjikan. Fondasinya ada, tinggal perlu usaha dan komunikasi yang jujur supaya makin kokoh. Jangan memendam unek-unek terlalu lama, karena pasangan ini sebenarnya cepat baikan kalau sudah ngobrol dari hati ke hati. Pelan-pelan saja, yang penting sama-sama mau berjuang."
            persen >= 40 -> "Banyak Tantangan" to
                "Perjalanan $nama1 dan $nama2 tidak akan selalu mulus, tapi bukan berarti tidak mungkin. Kalian berdua punya gaya yang cukup berbeda, jadi kuncinya ada di saling mengalah dan tidak mudah tersinggung. Anggap saja ini hubungan versi mode sulit: capek di awal, tapi kalau berhasil, ceritanya bakal paling berkesan."
            else -> "Ujian Berat" to
                "Skor $nama1 dan $nama2 memang rendah, tapi tenang, ini cuma ramalan hiburan. Semesta sepertinya sedang menguji kesabaran kalian berdua. Kalau memang sama-sama suka, buktikan ramalan ini salah: mulai dari hal kecil, misalnya saling mendengar tanpa memotong pembicaraan. Siapa tahu justru dari ujian berat lahir cerita yang paling manis."
        }
    }
}
