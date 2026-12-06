package com.aramxbt.tebakjodoh

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.Calendar

class MainActivity : Activity() {

    private lateinit var scrollMain: ScrollView
    private lateinit var inputNama1: EditText
    private lateinit var inputNama2: EditText
    private lateinit var txtTgl1: TextView
    private lateinit var txtTgl2: TextView
    private lateinit var layoutHasil: LinearLayout
    private lateinit var txtPasangan: TextView
    private lateinit var txtPersen: TextView
    private lateinit var progressCinta: ProgressBar
    private lateinit var txtHati: TextView
    private lateinit var txtJudul: TextView
    private lateinit var txtRamalan: TextView
    private lateinit var txtKelebihan: TextView
    private lateinit var txtTantangan: TextView
    private lateinit var txtSaran: TextView
    private lateinit var layoutZodiak: LinearLayout
    private lateinit var txtZodiak: TextView
    private lateinit var txtZodiakNote: TextView
    private lateinit var layoutRiwayat: LinearLayout
    private lateinit var layoutRiwayatList: LinearLayout

    private lateinit var prefs: SharedPreferences

    // Selected birth dates (null = not filled). Dates never change the score.
    private var lahir1: Calendar? = null
    private var lahir2: Calendar? = null

    // Last computed result, used by the share button.
    private var lastNama1: String = ""
    private var lastNama2: String = ""
    private var lastPersen: Int = 0
    private var lastJudul: String = ""

    private data class RiwayatEntry(val nama1: String, val nama2: String, val persen: Int, val judul: String)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("tebak_jodoh", MODE_PRIVATE)

        scrollMain = findViewById(R.id.scrollMain)
        inputNama1 = findViewById(R.id.inputNama1)
        inputNama2 = findViewById(R.id.inputNama2)
        txtTgl1 = findViewById(R.id.txtTgl1)
        txtTgl2 = findViewById(R.id.txtTgl2)
        val btnHitung = findViewById<Button>(R.id.btnHitung)
        layoutHasil = findViewById(R.id.layoutHasil)
        txtPasangan = findViewById(R.id.txtPasangan)
        txtPersen = findViewById(R.id.txtPersen)
        progressCinta = findViewById(R.id.progressCinta)
        txtHati = findViewById(R.id.txtHati)
        txtJudul = findViewById(R.id.txtJudul)
        txtRamalan = findViewById(R.id.txtRamalan)
        txtKelebihan = findViewById(R.id.txtKelebihan)
        txtTantangan = findViewById(R.id.txtTantangan)
        txtSaran = findViewById(R.id.txtSaran)
        layoutZodiak = findViewById(R.id.layoutZodiak)
        txtZodiak = findViewById(R.id.txtZodiak)
        txtZodiakNote = findViewById(R.id.txtZodiakNote)
        val btnBagikan = findViewById<Button>(R.id.btnBagikan)
        layoutRiwayat = findViewById(R.id.layoutRiwayat)
        layoutRiwayatList = findViewById(R.id.layoutRiwayatList)

        txtTgl1.setOnClickListener { pilihTanggal(true) }
        txtTgl2.setOnClickListener { pilihTanggal(false) }

        btnHitung.setOnClickListener { hitungDanTampilkan() }
        btnBagikan.setOnClickListener { bagikanHasil() }

        tampilkanRiwayat()
    }

    // ------------------------------------------------------------------
    // Main flow
    // ------------------------------------------------------------------

    private fun hitungDanTampilkan() {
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
        if (!valid) return

        val persen = hitungKecocokan(nama1, nama2)
        val tier = tierDari(persen)
        val judul = JUDUL[tier]
        val ramalan = RAMALAN[tier](nama1, nama2)

        lastNama1 = nama1
        lastNama2 = nama2
        lastPersen = persen
        lastJudul = judul

        txtPasangan.text = "$nama1  +  $nama2"
        txtHati.text = barisanHati(persen)
        txtJudul.text = judul
        txtRamalan.text = ramalan
        txtKelebihan.text = KELEBIHAN[tier][pilihIndeks(nama1, nama2, "kelebihan", 3)]
        txtTantangan.text = TANTANGAN[tier][pilihIndeks(nama1, nama2, "tantangan", 3)]
        txtSaran.text = SARAN[tier][pilihIndeks(nama1, nama2, "saran", 3)]

        // Optional zodiac enrichment (display only, score untouched).
        val z1 = lahir1?.let { zodiakDari(it.get(Calendar.DAY_OF_MONTH), it.get(Calendar.MONTH) + 1) }
        val z2 = lahir2?.let { zodiakDari(it.get(Calendar.DAY_OF_MONTH), it.get(Calendar.MONTH) + 1) }
        if (z1 != null && z2 != null) {
            txtZodiak.text = "$nama1: $z1   •   $nama2: $z2"
            txtZodiakNote.text = catatanZodiak(z1, z2)
            layoutZodiak.visibility = View.VISIBLE
        } else if (z1 != null || z2 != null) {
            val siapa = if (z1 != null) "$nama1: $z1" else "$nama2: $z2"
            txtZodiak.text = siapa
            txtZodiakNote.text = "Isi tanggal lahir keduanya untuk melihat catatan pasangan zodiak."
            layoutZodiak.visibility = View.VISIBLE
        } else {
            layoutZodiak.visibility = View.GONE
        }

        layoutHasil.visibility = View.VISIBLE
        animasiPersen(persen)

        simpanRiwayat(RiwayatEntry(nama1, nama2, persen, judul))
        tampilkanRiwayat()

        scrollMain.post { scrollMain.smoothScrollTo(0, layoutHasil.top) }
    }

    /** Count-up animation for the percentage and the progress bar. */
    private fun animasiPersen(target: Int) {
        val handler = Handler(Looper.getMainLooper())
        val durasi = 900L
        val langkah = 30L
        var berlalu = 0L
        val runnable = object : Runnable {
            override fun run() {
                berlalu += langkah
                val frac = (berlalu.toFloat() / durasi).coerceAtMost(1f)
                // Ease-out so it slows down near the final number.
                val eased = 1f - (1f - frac) * (1f - frac)
                val nilai = (target * eased).toInt()
                txtPersen.text = "$nilai%"
                progressCinta.progress = nilai
                if (frac < 1f) {
                    handler.postDelayed(this, langkah)
                } else {
                    txtPersen.text = "$target%"
                    progressCinta.progress = target
                }
            }
        }
        txtPersen.text = "0%"
        progressCinta.progress = 0
        handler.post(runnable)
    }

    // ------------------------------------------------------------------
    // Deterministic scoring (identical to v1 — results stay stable)
    // ------------------------------------------------------------------

    private fun normalisasi(nama: String): String =
        nama.lowercase().trim().replace(Regex("\\s+"), "")

    private fun hitungKecocokan(nama1: String, nama2: String): Int {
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

    /** Pick a stable variant index for an extra reading section. */
    private fun pilihIndeks(nama1: String, nama2: String, garam: String, jumlah: Int): Int {
        val pasangan = listOf(normalisasi(nama1), normalisasi(nama2)).sorted()
        val gabungan = pasangan[0] + "|" + pasangan[1] + "|" + garam
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(gabungan.toByteArray(Charsets.UTF_8))
        var nilai = 0L
        for (i in 4 until 8) {
            nilai = (nilai shl 8) or (digest[i].toLong() and 0xFF)
        }
        return (kotlin.math.abs(nilai) % jumlah).toInt()
    }

    /** Row of 10 hearts, filled according to the score. */
    private fun barisanHati(persen: Int): String {
        val penuh = kotlin.math.round(persen / 10.0).toInt().coerceIn(0, 10)
        val sb = StringBuilder()
        for (i in 1..10) {
            sb.append(if (i <= penuh) "\u2665" else "\u2661")
        }
        return sb.toString()
    }

    private fun tierDari(persen: Int): Int = when {
        persen >= 85 -> 0
        persen >= 70 -> 1
        persen >= 55 -> 2
        persen >= 40 -> 3
        else -> 4
    }

    // ------------------------------------------------------------------
    // Birth dates & zodiac
    // ------------------------------------------------------------------

    private fun pilihTanggal(pertama: Boolean) {
        val sekarang = if (pertama) lahir1 else lahir2
        val awal = (sekarang ?: Calendar.getInstance()).clone() as Calendar
        if (sekarang == null) awal.add(Calendar.YEAR, -20)
        val dialog = DatePickerDialog(
            this,
            { _, tahun, bulan, tanggal ->
                val terpilih = Calendar.getInstance()
                terpilih.set(tahun, bulan, tanggal)
                if (pertama) {
                    lahir1 = terpilih
                    txtTgl1.text = formatTanggal(terpilih)
                } else {
                    lahir2 = terpilih
                    txtTgl2.text = formatTanggal(terpilih)
                }
            },
            awal.get(Calendar.YEAR),
            awal.get(Calendar.MONTH),
            awal.get(Calendar.DAY_OF_MONTH)
        )
        dialog.show()
    }

    private fun formatTanggal(cal: Calendar): String {
        val bulan = arrayOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember"
        )
        return "${cal.get(Calendar.DAY_OF_MONTH)} ${bulan[cal.get(Calendar.MONTH)]} ${cal.get(Calendar.YEAR)}"
    }

    private fun zodiakDari(tanggal: Int, bulan: Int): String = when (bulan) {
        1 -> if (tanggal < 20) "Capricorn" else "Aquarius"
        2 -> if (tanggal < 19) "Aquarius" else "Pisces"
        3 -> if (tanggal < 21) "Pisces" else "Aries"
        4 -> if (tanggal < 20) "Aries" else "Taurus"
        5 -> if (tanggal < 21) "Taurus" else "Gemini"
        6 -> if (tanggal < 21) "Gemini" else "Cancer"
        7 -> if (tanggal < 23) "Cancer" else "Leo"
        8 -> if (tanggal < 23) "Leo" else "Virgo"
        9 -> if (tanggal < 23) "Virgo" else "Libra"
        10 -> if (tanggal < 23) "Libra" else "Scorpio"
        11 -> if (tanggal < 22) "Scorpio" else "Sagitarius"
        else -> if (tanggal < 22) "Sagitarius" else "Capricorn"
    }

    private fun elemen(zodiak: String): String = when (zodiak) {
        "Aries", "Leo", "Sagitarius" -> "Api"
        "Taurus", "Virgo", "Capricorn" -> "Tanah"
        "Gemini", "Libra", "Aquarius" -> "Udara"
        else -> "Air"
    }

    private fun catatanZodiak(z1: String, z2: String): String {
        val pasangan = listOf(elemen(z1), elemen(z2)).sorted()
        val kunci = pasangan[0] + "-" + pasangan[1]
        val catatan = when (kunci) {
            "Api-Api" -> "Sama-sama elemen Api: hubungan kalian penuh semangat dan spontanitas, seperti dua api yang saling membesarkan."
            "Tanah-Tanah" -> "Sama-sama elemen Tanah: kalian pasangan yang realistis dan setia, membangun cinta pelan tapi pasti."
            "Udara-Udara" -> "Sama-sama elemen Udara: obrolan kalian tidak pernah habis, hubungan terasa ringan dan penuh ide."
            "Air-Air" -> "Sama-sama elemen Air: kalian saling memahami perasaan tanpa banyak kata, ikatan emosinya dalam."
            "Api-Udara" -> "Api bertemu Udara: udara membuat api makin menyala. Kalian pasangan yang seru dan saling menginspirasi."
            "Api-Tanah" -> "Api bertemu Tanah: yang satu berani melangkah, yang satu menjaga tetap berpijak. Kalian saling melengkapi."
            "Air-Api" -> "Api bertemu Air: perpaduan yang menantang, gairah bertemu perasaan yang dalam. Kuncinya saling memahami ritme."
            "Tanah-Udara" -> "Tanah bertemu Udara: yang satu praktis, yang satu penuh ide. Kalau digabung, bisa jadi tim yang solid."
            "Air-Tanah" -> "Tanah bertemu Air: kombinasi klasik yang subur. Kalian saling menenangkan dan menumbuhkan."
            else -> "Udara bertemu Air: pikiran dan perasaan berjalan beriringan. Hubungan kalian lembut tapi penuh warna."
        }
        return "$z1 + $z2 — $catatan"
    }

    // ------------------------------------------------------------------
    // History (last 10, SharedPreferences)
    // ------------------------------------------------------------------

    private fun bacaRiwayat(): MutableList<RiwayatEntry> {
        val mentah = prefs.getString("riwayat", "") ?: ""
        val hasil = mutableListOf<RiwayatEntry>()
        if (mentah.isEmpty()) return hasil
        for (baris in mentah.split("\n")) {
            val bagian = baris.split("\u0001")
            if (bagian.size == 4) {
                hasil.add(RiwayatEntry(bagian[0], bagian[1], bagian[2].toIntOrNull() ?: 0, bagian[3]))
            }
        }
        return hasil
    }

    private fun simpanRiwayat(entry: RiwayatEntry) {
        val daftar = bacaRiwayat()
        daftar.removeAll { it.nama1 == entry.nama1 && it.nama2 == entry.nama2 }
        daftar.add(0, entry)
        val dipotong = daftar.take(10)
        val mentah = dipotong.joinToString("\n") { "${it.nama1}\u0001${it.nama2}\u0001${it.persen}\u0001${it.judul}" }
        prefs.edit().putString("riwayat", mentah).apply()
    }

    private fun tampilkanRiwayat() {
        val daftar = bacaRiwayat()
        layoutRiwayatList.removeAllViews()
        if (daftar.isEmpty()) {
            layoutRiwayat.visibility = View.GONE
            return
        }
        layoutRiwayat.visibility = View.VISIBLE
        val density = resources.displayMetrics.density
        for (entry in daftar) {
            val tv = TextView(this)
            tv.text = "${entry.nama1} + ${entry.nama2}  —  ${entry.persen}% (${entry.judul})"
            tv.textSize = 15f
            tv.setTextColor(Color.parseColor("#3E2723"))
            tv.setBackgroundResource(R.drawable.bg_input)
            val pad = (12 * density).toInt()
            tv.setPadding(pad, pad, pad, pad)
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = (8 * density).toInt()
            tv.layoutParams = lp
            tv.setOnClickListener {
                inputNama1.setText(entry.nama1)
                inputNama2.setText(entry.nama2)
                scrollMain.post { scrollMain.smoothScrollTo(0, 0) }
                Toast.makeText(this, "Nama terisi, tinggal tekan Hitung Jodoh", Toast.LENGTH_SHORT).show()
            }
            layoutRiwayatList.addView(tv)
        }
    }

    // ------------------------------------------------------------------
    // Share card (drawn on Canvas, 1080x1350)
    // ------------------------------------------------------------------

    private fun bagikanHasil() {
        if (lastNama1.isEmpty()) {
            Toast.makeText(this, "Hitung dulu hasilnya ya", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val bitmap = buatKartuHasil()
            val dir = File(cacheDir, "shared")
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, "hasil-tebak-jodoh.png")
            FileOutputStream(file).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
            val uri = FileProvider.getUriForFile(this, "com.aramxbt.tebakjodoh.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Hasil Tebak Jodoh kami: $lastNama1 + $lastNama2 = $lastPersen% ($lastJudul) \u2764"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Bagikan hasil"))
        } catch (e: Exception) {
            Toast.makeText(this, "Maaf, kartu hasil gagal dibuat", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buatKartuHasil(): Bitmap {
        val w = 1080
        val h = 1350
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Soft pink gradient background.
        val grad = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            Color.parseColor("#FFF5F7"), Color.parseColor("#FCE4EC"),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = grad })

        // Header band.
        canvas.drawRect(0f, 0f, w.toFloat(), 200f, Paint().apply {
            color = Color.parseColor("#E91E63"); style = Paint.Style.FILL
        })
        val pTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 92f; isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Tebak Jodoh", w / 2f, 132f, pTitle)
        val pSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8BBD0"); textSize = 40f; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Kalkulator Kecocokan Cinta", w / 2f, 182f, pSub)

        // Big heart.
        gambarHati(canvas, w / 2f, 430f, 300f, Color.parseColor("#E91E63"))
        gambarHati(canvas, 130f, 320f, 70f, Color.parseColor("#F48FB1"))
        gambarHati(canvas, 950f, 320f, 70f, Color.parseColor("#F48FB1"))

        // Names.
        val pNama = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#3E2723"); isFakeBoldText = true; textAlign = Paint.Align.CENTER
        }
        var namaSize = 64f
        pNama.textSize = namaSize
        val teksNama = "$lastNama1  +  $lastNama2"
        while (pNama.measureText(teksNama) > 940f && namaSize > 30f) {
            namaSize -= 4f
            pNama.textSize = namaSize
        }
        canvas.drawText(teksNama, w / 2f, 720f, pNama)

        // Big percentage.
        val pPersen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E91E63"); textSize = 300f; isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("$lastPersen%", w / 2f, 990f, pPersen)

        // Tier title.
        val pJudul = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#AD1457"); textSize = 76f; isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(lastJudul, w / 2f, 1095f, pJudul)

        // Hearts row.
        val pHati = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E91E63"); textSize = 72f; textAlign = Paint.Align.CENTER
        }
        canvas.drawText(barisanHati(lastPersen), w / 2f, 1185f, pHati)

        // Footer watermark.
        val pFooter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6D4C41"); textSize = 38f; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Dibuat dengan aplikasi Tebak Jodoh", w / 2f, 1270f, pFooter)
        val pFooter2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8D6E63"); textSize = 32f; textAlign = Paint.Align.CENTER
        }
        canvas.drawText("Hanya untuk hiburan ya", w / 2f, 1318f, pFooter2)

        return bmp
    }

    /** Draw a heart centred at (cx, cy) with nominal radius u. */
    private fun gambarHati(canvas: Canvas, cx: Float, cy: Float, u: Float, warna: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = warna; style = Paint.Style.FILL }
        val path = Path()
        path.moveTo(cx - 0.55f * u, cy - 0.02f * u)
        path.lineTo(cx, cy + 0.62f * u)
        path.lineTo(cx + 0.55f * u, cy - 0.02f * u)
        path.lineTo(cx, cy - 0.22f * u)
        path.close()
        canvas.drawPath(path, p)
        canvas.drawCircle(cx - 0.28f * u, cy - 0.20f * u, 0.30f * u, p)
        canvas.drawCircle(cx + 0.28f * u, cy - 0.20f * u, 0.30f * u, p)
    }

    // ------------------------------------------------------------------
    // Reading content
    // ------------------------------------------------------------------

    companion object {
        private val JUDUL = arrayOf(
            "Jodoh Sejati", "Cocok Banget", "Lumayan Serasi", "Banyak Tantangan", "Ujian Berat"
        )

        private val RAMALAN: Array<(String, String) -> String> = arrayOf(
            { n1, n2 -> "Wah, $n1 dan $n2 ini pasangan langka. Cara kalian saling memahami itu alami, seperti memang sudah ditakdirkan bertemu. Tetap jaga rasa saling percaya, karena kombinasi sekuat ini sayang kalau rusak hanya karena gengsi. Kalau belum resmi, ini sinyal keras dari semesta: maju terus, jangan ragu!" },
            { n1, n2 -> "$n1 dan $n2 punya kecocokan yang kuat. Obrolan nyambung, selera humor sejalan, dan beda pendapat pun jarang jadi besar. Paling-paling sesekali ada gesekan kecil soal hal sepele, misalnya soal mau makan di mana. Sisanya? Tinggal keberanian untuk melangkah lebih jauh." },
            { n1, n2 -> "Kecocokan $n1 dan $n2 ada di jalur yang menjanjikan. Fondasinya ada, tinggal perlu usaha dan komunikasi yang jujur supaya makin kokoh. Jangan memendam unek-unek terlalu lama, karena pasangan ini sebenarnya cepat baikan kalau sudah ngobrol dari hati ke hati. Pelan-pelan saja, yang penting sama-sama mau berjuang." },
            { n1, n2 -> "Perjalanan $n1 dan $n2 tidak akan selalu mulus, tapi bukan berarti tidak mungkin. Kalian berdua punya gaya yang cukup berbeda, jadi kuncinya ada di saling mengalah dan tidak mudah tersinggung. Anggap saja ini hubungan versi mode sulit: capek di awal, tapi kalau berhasil, ceritanya bakal paling berkesan." },
            { n1, n2 -> "Skor $n1 dan $n2 memang rendah, tapi tenang, ini cuma ramalan hiburan. Semesta sepertinya sedang menguji kesabaran kalian berdua. Kalau memang sama-sama suka, buktikan ramalan ini salah: mulai dari hal kecil, misalnya saling mendengar tanpa memotong pembicaraan. Siapa tahu justru dari ujian berat lahir cerita yang paling manis." }
        )

        private val KELEBIHAN: Array<Array<String>> = arrayOf(
            arrayOf(
                "Kalian bisa saling membaca pikiran. Satu kedipan mata saja sudah cukup untuk saling paham.",
                "Selera humor kalian nyambung total. Obrolan receh pun bisa berubah jadi kenangan manis.",
                "Kalian saling mendukung tanpa diminta. Saat satu jatuh, yang lain otomatis jadi penopang."
            ),
            arrayOf(
                "Obrolan kalian mengalir tanpa jeda canggung. Topik apa pun terasa nyambung.",
                "Kalian cepat baikan setelah beda pendapat. Jarang ada drama yang berlarut-larut.",
                "Saling percaya sudah jadi modal besar kalian. Itu fondasi yang tidak semua pasangan punya."
            ),
            arrayOf(
                "Fondasi kalian sebenarnya kuat. Kalian sama-sama mau berusaha, dan itu modal utama.",
                "Saat sedang akur, kalian bisa jadi tim yang kompak. Banyak hal terasa lebih ringan berdua.",
                "Kalian punya cara unik untuk saling menenangkan. Tidak semua pasangan punya itu."
            ),
            arrayOf(
                "Perbedaan kalian justru bisa saling melengkapi. Yang satu menutup kekurangan yang lain.",
                "Kalau sudah sepakat soal satu hal, kalian berdua sama-sama gigih memperjuangkannya.",
                "Ada rasa penasaran yang membuat kalian terus ingin mengenal satu sama lain lebih dalam."
            ),
            arrayOf(
                "Kalau kalian bertahan, ikatan kalian akan sangat kuat. Ujian menempa hubungan yang asli.",
                "Kalian berdua punya kesempatan saling mengubah menjadi versi yang lebih baik.",
                "Cerita kalian tidak akan biasa-biasa saja. Pasangan ini berpotensi jadi kisah paling berkesan."
            )
        )

        private val TANTANGAN: Array<Array<String>> = arrayOf(
            arrayOf(
                "Justru karena terlalu cocok, waspadai rasa bosan. Sesekali coba hal baru berdua.",
                "Orang di sekitar kadang iri melihat kalian. Jaga privasi hubungan kalian baik-baik.",
                "Tantangan terbesar kalian adalah waktu. Jadwal padat bisa mencuri momen berdua."
            ),
            arrayOf(
                "Sesekali gengsi muncul di saat yang tidak tepat. Siapa cepat minta maaf, dia yang menang.",
                "Perbedaan kecil soal kebiasaan harian bisa jadi ganjalan. Bicarakan sebelum menumpuk.",
                "Godaan terbesar kalian adalah rasa nyaman. Jangan sampai berhenti saling berusaha."
            ),
            arrayOf(
                "Komunikasi adalah ujian utama kalian. Salah paham kecil bisa membesar kalau dibiarkan.",
                "Ego sesekali saling bertabrakan. Perlu ada yang mau mengalah lebih dulu.",
                "Ritme kalian kadang tidak sejalan. Satu ingin cepat, satu ingin santai."
            ),
            arrayOf(
                "Gaya komunikasi kalian cukup berbeda. Perlu usaha ekstra untuk saling memahami.",
                "Kecemburuan bisa muncul tiba-tiba. Kepercayaan harus dibangun pelan-pelan.",
                "Lingkungan dan perbedaan kebiasaan bisa ikut menguji kalian. Tetap kompak menghadapinya."
            ),
            arrayOf(
                "Hampir semua hal butuh kompromi di hubungan ini. Kesabaran kalian benar-benar diuji.",
                "Salah paham mudah sekali terjadi. Setiap kata perlu dipilih dengan hati-hati.",
                "Perbedaan prinsip bisa jadi tembok besar. Kejujuran sejak awal adalah kuncinya."
            )
        )

        private val SARAN: Array<Array<String>> = arrayOf(
            arrayOf(
                "Jangan tunda rencana baik kalian. Semesta sudah memberi lampu hijau, tinggal gas.",
                "Rayakan hal-hal kecil berdua. Kebiasaan sederhana itulah yang menjaga api tetap menyala.",
                "Tuliskan impian bersama kalian. Pasangan sekuat ini pantas punya target besar."
            ),
            arrayOf(
                "Jadwalkan waktu khusus berdua tiap minggu. Konsistensi kecil dampaknya besar.",
                "Ungkapkan rasa sayang dengan cara yang disukai pasangan, bukan cuma cara kalian.",
                "Kalau ada unek-unek, sampaikan hari itu juga. Jangan dipendam sampai meledak."
            ),
            arrayOf(
                "Biasakan ngobrol dari hati ke hati sebelum tidur. Sepuluh menit saja sudah cukup.",
                "Hargai perbedaan kecil pasangan. Tidak semua hal harus dibuat sama.",
                "Mulai dari satu kebiasaan baik berdua. Dari situ keakraban akan tumbuh sendiri."
            ),
            arrayOf(
                "Turunkan ego satu tingkat saja. Banyak masalah selesai hanya dengan itu.",
                "Cari satu hobi atau aktivitas bersama. Pengalaman bersama mempererat ikatan.",
                "Jangan bandingkan hubungan kalian dengan pasangan lain. Jalur kalian memang berbeda."
            ),
            arrayOf(
                "Mulai dari mendengar tanpa memotong pembicaraan. Itu langkah kecil dengan dampak besar.",
                "Buktikan ramalan ini salah bersama-sama. Anggap skor ini tantangan, bukan vonis.",
                "Kalau memang sama-sama suka, jangan menyerah di awal. Semua pasangan kuat pernah diuji."
            )
        )
    }
}
