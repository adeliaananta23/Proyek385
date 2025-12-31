package com.adel.proyek385

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.Spinner
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.google.firebase.database.FirebaseDatabase
import com.adel.proyek385.R
import java.io.ByteArrayOutputStream

class ReportWasteActivity : AppCompatActivity() {
    private lateinit var ivPreview: ImageView
    private lateinit var etLokasi: EditText
    private lateinit var spinnerJenisSampah: Spinner
    private lateinit var etDeskripsi: EditText

    private val cameraLauncher: ActivityResultLauncher<Intent> = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val imageBitmap = result.data?.extras?.get("data") as Bitmap
            ivPreview.setImageBitmap(imageBitmap)
        }
    }

    private val requestPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted: Boolean ->
        if (isGranted) {
            launchCamera()
        } else {
            Toast.makeText(this, "Izin kamera ditolak", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_report_waste)

        // Initialize Cloudinary (Gunakan config yang sudah ada di kode Anda)
        val config = mapOf(
            "cloud_name" to "dz6ze5afv",
            "api_key" to "982434121677945",
            "api_secret" to "7MvuVbFYGTGyc--bYLYBZy_b5Ic"
        )

        // Cek apakah MediaManager sudah diinisialisasi untuk mencegah error crash
        try { MediaManager.init(this, config) } catch (e: Exception) {}

        ivPreview = findViewById(R.id.iv_preview)
        etLokasi = findViewById(R.id.et_lokasi)
        spinnerJenisSampah = findViewById(R.id.spinner_jenis_sampah)
        etDeskripsi = findViewById(R.id.et_deskripsi)

        val btnTakePhoto: Button = findViewById(R.id.btn_take_photo)
        val btnKirimLaporan: Button = findViewById(R.id.btn_kirim_laporan)

        val jenisSampahAdapter = ArrayAdapter.createFromResource(
            this,
            R.array.jenis_sampah_array,
            android.R.layout.simple_spinner_item
        )
        jenisSampahAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerJenisSampah.adapter = jenisSampahAdapter

        btnTakePhoto.setOnClickListener { checkCameraPermissionAndLaunch() }
        btnKirimLaporan.setOnClickListener { uploadImageAndSaveReport() }
    }

    private fun checkCameraPermissionAndLaunch() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            launchCamera()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCamera() {
        val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        cameraLauncher.launch(cameraIntent)
    }

    private fun uploadImageAndSaveReport() {
        val drawable = ivPreview.drawable
        if (drawable == null || drawable !is BitmapDrawable) {
            Toast.makeText(this, "Ambil gambar terlebih dahulu", Toast.LENGTH_SHORT).show()
            return
        }

        val bitmap = drawable.bitmap
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, baos)
        val data = baos.toByteArray()

        MediaManager.get().upload(data).callback(object : UploadCallback {
            override fun onStart(requestId: String) {}
            override fun onProgress(requestId: String, bytes: Long, totalBytes: Long) {}
            override fun onSuccess(requestId: String, resultData: Map<*, *>) {
                val imageUrl = resultData["secure_url"].toString()
                saveReport(imageUrl)
            }
            override fun onError(requestId: String, error: ErrorInfo) {
                Toast.makeText(applicationContext, "Gagal: ${error.description}", Toast.LENGTH_LONG).show()
            }
            override fun onReschedule(requestId: String, error: ErrorInfo) {}
        }).dispatch()
    }

    private fun saveReport(imageUrl: String) {
        val database = FirebaseDatabase.getInstance().getReference("reports")
        val reportId = database.push().key ?: return

        val report = Report(
            id = reportId,
            lokasi = etLokasi.text.toString(),
            jenisSampah = spinnerJenisSampah.selectedItem.toString(),
            deskripsi = etDeskripsi.text.toString(),
            imageUrl = imageUrl,
            timestamp = System.currentTimeMillis(),
            status = "Menunggu"
        )

        database.child(reportId).setValue(report)
            .addOnSuccessListener {
                // TAMBAHAN: Update poin user saat berhasil lapor
                updateUserPoints(10) // Memberi 10 poin per laporan

                Toast.makeText(this, "Laporan dikirim! +10 Poin", Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Gagal: ${e.message}", Toast.LENGTH_SHORT).show()
            }
    }

    // FUNGSI BARU UNTUK MENAMBAH POIN
    private fun updateUserPoints(pointsToAdd: Int) {
        // "user_123" adalah ID statis, nantinya bisa diganti dengan ID dari FirebaseAuth
        val userPointsRef = FirebaseDatabase.getInstance().getReference("users").child("user_123").child("points")

        userPointsRef.get().addOnSuccessListener { snapshot ->
            val currentPoints = snapshot.getValue(Int::class.java) ?: 0
            userPointsRef.setValue(currentPoints + pointsToAdd)
        }
    }
}