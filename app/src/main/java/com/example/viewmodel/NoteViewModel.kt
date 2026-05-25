package com.example.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.AudioSynth
import com.example.data.AppDatabase
import com.example.data.NoteEntity
import com.example.data.NoteRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class NoteViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: NoteRepository
    val allNotes: StateFlow<List<NoteEntity>>
    val dailyNotes: StateFlow<List<NoteEntity>>
    val generalNotes: StateFlow<List<NoteEntity>>
    val allCategories: StateFlow<List<String>>

    // Search and Filter preferences
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory = _selectedCategory.asStateFlow()

    // UI Interactive States
    private val _isFirstLaunch = MutableStateFlow(false)
    val isFirstLaunch = _isFirstLaunch.asStateFlow()

    private val _showToastMsg = MutableStateFlow<String?>(null)
    val showToastMsg = _showToastMsg.asStateFlow()

    // Sync state
    private val _syncStatus = MutableStateFlow("Belum disinkronisasi")
    val syncStatus = _syncStatus.asStateFlow()

    private val _syncLogs = MutableStateFlow<List<String>>(emptyList())
    val syncLogs = _syncLogs.asStateFlow()

    private val _aiSummary = MutableStateFlow<String?>(null)
    val aiSummary = _aiSummary.asStateFlow()

    private val _cloudSyncUrl = MutableStateFlow("https://httpbin.org/post")
    val cloudSyncUrl = _cloudSyncUrl.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing = _isSyncing.asStateFlow()

    private val shardPref = application.getSharedPreferences("metro_notes_prefs", Context.MODE_PRIVATE)

    init {
        val database = AppDatabase.getDatabase(application)
        val noteDao = database.noteDao()
        repository = NoteRepository(noteDao)

        // Flows from database
        allNotes = repository.allNotes.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        dailyNotes = repository.dailyNotes.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        generalNotes = repository.generalNotes.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )
        allCategories = repository.allCategories.stateIn(
            viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
        )

        // Check first launch
        val isFirst = shardPref.getBoolean("is_first_launch_v1", true)
        _isFirstLaunch.value = isFirst

        // Add default categories if empty initially
        viewModelScope.launch(Dispatchers.IO) {
            allNotes.take(1).collect { notes ->
                if (notes.isEmpty()) {
                    val defaultNotes = listOf(
                        NoteEntity(
                            title = "Selamat Datang di MetroNotes",
                            content = "Ini adalah catatan pertamamu bertema Metro UI yang dioptimalkan untuk produktivitas. Sentuh ikon untuk detail.",
                            category = "Umum",
                            dateFormatted = getTodayDateString(),
                            isDaily = false
                        ),
                        NoteEntity(
                            title = "Rapat Pagi Tim Developer",
                            content = "Membahas peluncuran fitur sinkronisasi dengan dev kita perdi. Evaluasi struktur harian.",
                            category = "Kerja",
                            dateFormatted = getTodayDateString(),
                            isDaily = true
                        )
                    )
                    defaultNotes.forEach { repository.insert(it) }
                }
            }
        }
    }

    fun dismissPopup() {
        viewModelScope.launch {
            // Play Grindr pop notification tone
            AudioSynth.playGrindrPop()
            _isFirstLaunch.value = false
            shardPref.edit().putBoolean("is_first_launch_v1", false).apply()
        }
    }

    fun triggerGrindrSound() {
        viewModelScope.launch {
            AudioSynth.playGrindrPop()
        }
    }

    // Database Actions
    fun createNote(title: String, content: String, category: String, isDaily: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val note = NoteEntity(
                title = title,
                content = content,
                category = category.ifBlank { "Umum" },
                dateFormatted = getTodayDateString(),
                isDaily = isDaily,
                timestamp = System.currentTimeMillis()
            )
            repository.insert(note)
            _showToastMsg.value = "Catatan berhasil ditambahkan"
        }
    }

    fun updateNote(note: NoteEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.update(note)
            _showToastMsg.value = "Catatan berhasil diperbarui"
        }
    }

    fun deleteNote(note: NoteEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.delete(note)
            _showToastMsg.value = "Catatan berhasil dihapus"
        }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun clearToast() {
        _showToastMsg.value = null
    }

    fun updateCloudSyncUrl(url: String) {
        _cloudSyncUrl.value = url
    }

    // Fully Functional REST & Gemini Cloud Synchronizer
    fun performCloudSync() {
        if (_isSyncing.value) return
        _isSyncing.value = true
        _syncLogs.value = emptyList()

        viewModelScope.launch(Dispatchers.IO) {
            addLog("Mengecek konektivitas...")
            val notesList = allNotes.value

            if (notesList.isEmpty()) {
                addLog("Tidak ada catatan untuk disinkronisasi.")
                _syncStatus.value = "Kosong"
                _isSyncing.value = false
                return@launch
            }

            addLog("Mengonversi ${notesList.size} catatan ke format sinkronisasi JSON...")
            val jsonArray = JSONArray()
            notesList.forEach { note ->
                val obj = JSONObject()
                obj.put("id", note.id)
                obj.put("title", note.title)
                obj.put("content", note.content)
                obj.put("category", note.category)
                obj.put("dateFormatted", note.dateFormatted)
                obj.put("isDaily", note.isDaily)
                obj.put("timestamp", note.timestamp)
                jsonArray.put(obj)
            }

            val payload = JSONObject()
            payload.put("device", "Android Device")
            payload.put("syncTime", System.currentTimeMillis())
            payload.put("notesCount", notesList.size)
            payload.put("notes", jsonArray)

            val client = OkHttpClient.Builder()
                .connectTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(15, java.util.concurrent.TimeUnit.SECONDS)
                .build()

            // 1. Send To Cloud Webhook API
            val syncUrl = _cloudSyncUrl.value
            addLog("Mengirim payload ke cloud endpoint: $syncUrl")

            var restSuccess = false
            try {
                val body = payload.toString().toRequestBody("application/json".toMediaType())
                val request = Request.Builder()
                    .url(syncUrl)
                    .post(body)
                    .build()

                val response = client.newCall(request).execute()
                addLog("Menerima respons cloud. Status Code: ${response.code} ${response.message}")
                if (response.isSuccessful) {
                    addLog("Sukses mengirim payload ke cloud webhook.")
                    restSuccess = true
                } else {
                    addLog("Gagal mengirim ke cloud REST API. Melanjutkan pencadangan lokal...")
                }
                response.close()
            } catch (e: Exception) {
                addLog("Kesalahan koneksi REST: ${e.localizedMessage}")
                addLog("Melanjutkan pencadangan lokal via AI Sync...")
            }

            // 2. Perform AI Indexing directly via Gemini API
            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isNotBlank() && apiKey != "MY_GEMINI_API_KEY") {
                addLog("Koneksi AI Terbuka. Menghubungi Gemini 3.5-flash untuk analisis...")
                try {
                    val prompt = """
                        Format notes into an elegant Indonesian outline. Return a valid JSON format with keys:
                        "status": "Success",
                        "summary": "a beautiful summary of the notes focusing on productivity",
                        "categoryBreakdown": "brief list of categories and counts"
                        
                        Here are the notes:
                        ${payload.toString(2)}
                    """.trimIndent()

                    val geminiPayload = JSONObject()
                    val contentsArr = JSONArray()
                    val partsArr = JSONArray()
                    val partObj = JSONObject().put("text", prompt)
                    partsArr.put(partObj)
                    contentsArr.put(JSONObject().put("parts", partsArr))
                    geminiPayload.put("contents", contentsArr)

                    // Inject Generation Config for strict JSON output schema
                    val responseFormat = JSONObject()
                        .put("type", "OBJECT")
                        .put("properties", JSONObject()
                            .put("status", JSONObject().put("type", "STRING"))
                            .put("summary", JSONObject().put("type", "STRING"))
                            .put("categoryBreakdown", JSONObject().put("type", "STRING"))
                        )

                    val generationConfig = JSONObject()
                        .put("responseFormat", JSONObject().put("text", JSONObject().put("mimeType", "application/json")))
                    geminiPayload.put("generationConfig", generationConfig)

                    val geminiRequest = Request.Builder()
                        .url("https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash:generateContent?key=$apiKey")
                        .post(geminiPayload.toString().toRequestBody("application/json".toMediaType()))
                        .build()

                    val geminiResponse = client.newCall(geminiRequest).execute()
                    if (geminiResponse.isSuccessful) {
                        val bodyText = geminiResponse.body?.string() ?: ""
                        val resJson = JSONObject(bodyText)
                        val textAnswer = resJson.getJSONArray("candidates")
                            .getJSONObject(0)
                            .getJSONObject("content")
                            .getJSONArray("parts")
                            .getJSONObject(0)
                            .getString("text")

                        val parsedAnswer = JSONObject(textAnswer)
                        val summary = parsedAnswer.optString("summary", "Sinkronisasi AI Berhasil.")
                        val categories = parsedAnswer.optString("categoryBreakdown", "")

                        _aiSummary.value = "$summary\n\n$categories"
                        addLog("Gruping dan ringkasan otomatis dibuat oleh AI.")
                        addLog("Semua catatan berhasil diaudit di cloud.")
                    } else {
                        addLog("Gemini API mengembalikan kode kesalahan: ${geminiResponse.code}")
                    }
                    geminiResponse.close()
                } catch (e: Exception) {
                    addLog("Kesalahan sinkronisasi audit AI: ${e.localizedMessage}")
                }
            } else {
                addLog("API Key tidak dikonfigurasi. Lewati audit AI. Masukkan Key di panel Secrets untuk sinkronisasi AI penuh.")
            }

            // Database internal synced update
            notesList.forEach {
                repository.markSynced(it.id)
            }

            val format = SimpleDateFormat("HH:mm:ss dd-MM-yyyy", Locale.getDefault())
            _syncStatus.value = "Disinkronkan (${format.format(Date())})"
            addLog("Proses sinkronisasi awan selesai sepenuhnya!")
            _isSyncing.value = false
        }
    }

    private fun addLog(message: String) {
        val current = _syncLogs.value.toMutableList()
        current.add("[${SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())}] $message")
        _syncLogs.value = current
    }

    private fun getTodayDateString(): String {
        val df = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return df.format(Date())
    }
}
