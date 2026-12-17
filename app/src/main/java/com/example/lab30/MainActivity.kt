package com.example.lab30

import android.app.Activity
import android.os.Bundle
import com.example.lab30.databinding.ActivityMainBinding
import android.content.Intent
import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.provider.MediaStore
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import java.io.File
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var voice: TextToSpeech
    private val picture by lazy { File(filesDir, "photo.jpg") }

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.note.setText(getPreferences(MODE_PRIVATE).getString("text", ""))
        if (picture.exists()) binding.preview.setImageBitmap(BitmapFactory.decodeFile(picture.path))
        binding.speak.isEnabled = false
        voice = TextToSpeech(this) { result ->
            if (isDestroyed) return@TextToSpeech
            if (result == TextToSpeech.SUCCESS && voice.setLanguage(Locale("ru")) >= 0) {
                binding.speak.isEnabled = true
            } else binding.status.text = "Установите русский голос синтезатора"
        }
        binding.speak.setOnClickListener {
            val text = binding.note.text.toString()
            if (text.isBlank()) binding.note.error = "Введите текст"
            else if (voice.speak(text, TextToSpeech.QUEUE_FLUSH, null, "note") == TextToSpeech.ERROR)
                binding.status.text = "Не удалось прочитать текст"
        }
        binding.dictate.setOnClickListener {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            open(intent, 1)
        }
        binding.photo.setOnClickListener { open(Intent(MediaStore.ACTION_IMAGE_CAPTURE), 2) }
    }

    private fun open(intent: Intent, code: Int) {
        try {
            startActivityForResult(intent, code)
        } catch (e: ActivityNotFoundException) {
            binding.status.text = if (code == 1) "Нет распознавания речи" else "Камера недоступна"
        } catch (e: SecurityException) {
            binding.status.text = "Доступ запрещён"
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) {
            binding.status.text = "Действие отменено"
            return
        }
        if (requestCode == 1) {
            val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!text.isNullOrBlank()) binding.note.setText(text)
            binding.status.text = if (text.isNullOrBlank()) "Речь не распознана" else "Проверьте подпись"
        } else if (requestCode == 2) {
            val image = data?.extras?.get("data") as? Bitmap
            if (image == null) {
                binding.status.text = "Камера не вернула снимок"
                return
            }
            binding.preview.setImageBitmap(image)
            val saved = runCatching {
                picture.outputStream().use { image.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            }.getOrDefault(false)
            binding.status.text = if (saved) "Миниатюра сохранена" else "Ошибка сохранения"
        }
    }

    override fun onPause() {
        getPreferences(MODE_PRIVATE).edit().putString("text", binding.note.text.toString()).apply()
        voice.stop()
        super.onPause()
    }

    override fun onDestroy() {
        voice.shutdown()
        super.onDestroy()
    }
}
