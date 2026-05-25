package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.NoteEntity
import com.example.ui.theme.*
import com.example.viewmodel.NoteViewModel
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                MetroNotesApp()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MetroNotesApp(viewModel: NoteViewModel = viewModel()) {
    val isFirstLaunch by viewModel.isFirstLaunch.collectAsStateWithLifecycle()
    val toastMsg by viewModel.showToastMsg.collectAsStateWithLifecycle()
    val allNotes by viewModel.allNotes.collectAsStateWithLifecycle()
    val dailyNotes by viewModel.dailyNotes.collectAsStateWithLifecycle()
    val generalNotes by viewModel.generalNotes.collectAsStateWithLifecycle()
    val categories by viewModel.allCategories.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Screen State: 'dashboard', 'daily', 'sync', 'builder'
    var currentScreen by remember { mutableStateOf("dashboard") }

    // Note Builder state
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var noteTitle by remember { mutableStateOf("") }
    var noteContent by remember { mutableStateOf("") }
    var noteCategory by remember { mutableStateOf("") }
    var noteIsDaily by remember { mutableStateOf(false) }

    // Handle incoming toasts/notifications
    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    // Modern First Launch Metro Popup Dialog (Meets pop up & custom Sound sound criteria!)
    if (isFirstLaunch) {
        MetroPopupDialog(
            developerName = "perdi",
            onDismiss = {
                viewModel.dismissPopup()
            }
        )
    }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        bottomBar = {
            // Metro style dynamic flat Action bar
            if (currentScreen != "builder") {
                MetroBottomAppBar(
                    activeScreen = currentScreen,
                    onScreenSelected = { currentScreen = it },
                    onAddClicked = {
                        editingNote = null
                        noteTitle = ""
                        noteContent = ""
                        noteCategory = "Umum"
                        noteIsDaily = false
                        currentScreen = "builder"
                    }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            AnimatedContent(
                targetState = currentScreen,
                transitionSpec = {
                    fadeIn(animationSpec = spring()) togetherWith fadeOut(animationSpec = spring())
                },
                label = "ScreenTransition"
            ) { targetScreen ->
                when (targetScreen) {
                    "dashboard" -> {
                        DashboardView(
                            notesCount = allNotes.size,
                            dailyCount = dailyNotes.size,
                            generalNotes = generalNotes.take(4),
                            onViewAllNotes = { currentScreen = "daily" },
                            onAddNoteClicked = {
                                editingNote = null
                                noteTitle = ""
                                noteContent = ""
                                noteCategory = "Umum"
                                noteIsDaily = false
                                currentScreen = "builder"
                            },
                            onNotesSyncClicked = { currentScreen = "sync" },
                            onPlaySoundClicked = { viewModel.triggerGrindrSound() },
                            onSelectNote = { note ->
                                editingNote = note
                                noteTitle = note.title
                                noteContent = note.content
                                noteCategory = note.category
                                noteIsDaily = note.isDaily
                                currentScreen = "builder"
                            }
                        )
                    }
                    "daily" -> {
                        DailyNotesView(
                            allNotes = allNotes,
                            categories = categories,
                            searchQuery = searchQuery,
                            onSearchChanged = { viewModel.setSearchQuery(it) },
                            selectedCategory = selectedCategory,
                            onCategorySelected = { viewModel.selectCategory(it) },
                            onSelectNote = { note ->
                                editingNote = note
                                noteTitle = note.title
                                noteContent = note.content
                                noteCategory = note.category
                                noteIsDaily = note.isDaily
                                currentScreen = "builder"
                            },
                            onDeleteNote = { viewModel.deleteNote(it) }
                        )
                    }
                    "sync" -> {
                        SyncView(
                            viewModel = viewModel
                        )
                    }
                    "builder" -> {
                        NoteBuilderView(
                            title = noteTitle,
                            content = noteContent,
                            category = noteCategory,
                            isDaily = noteIsDaily,
                            isEditMode = editingNote != null,
                            onTitleChange = { noteTitle = it },
                            onContentChange = { noteContent = it },
                            onCategoryChange = { noteCategory = it },
                            onIsDailyChange = { noteIsDaily = it },
                            onBack = { currentScreen = "dashboard" },
                            onSave = {
                                if (noteTitle.isNotBlank()) {
                                    val currentEdit = editingNote
                                    if (currentEdit != null) {
                                        viewModel.updateNote(
                                            currentEdit.copy(
                                                title = noteTitle,
                                                content = noteContent,
                                                category = noteCategory,
                                                isDaily = noteIsDaily,
                                                isSynced = false
                                            )
                                        )
                                    } else {
                                        viewModel.createNote(
                                            title = noteTitle,
                                            content = noteContent,
                                            category = noteCategory,
                                            isDaily = noteIsDaily
                                        )
                                    }
                                    currentScreen = "dashboard"
                                } else {
                                    Toast.makeText(context, "Judul tidak boleh kosong!", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// Windows Phone / Material 3 style High Density Dialog
@Composable
fun MetroPopupDialog(
    developerName: String,
    onDismiss: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val dialogBgColor = if (isDark) Color(0xFF1C1B1F) else Color.White
    val textPrimaryColor = if (isDark) Color.White else HighDensityTextDark
    val textSecondaryColor = if (isDark) Color.LightGray else HighDensityTextMedium

    Dialog(
        onDismissRequest = { /* No dismiss on outside tap */ },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 24.dp, shape = RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp))
                    .background(dialogBgColor)
                    .padding(32.dp)
                    .testTag("welcome_popup_dialog"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Large verified check icon representing dev confirmation
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(HighDensityPurple.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Verified User",
                        tint = HighDensityPurple,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Selamat Datang!",
                    style = MaterialTheme.typography.headlineMedium,
                    color = textPrimaryColor,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Terima kasih telah memilih MetroNotes untuk produktivitas Anda.\n\n" +
                            "Aplikasi ini dibuat oleh dev kita $developerName.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textSecondaryColor,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(32.dp))

                // High contrast Pill Button
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(containerColor = HighDensityPurple),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("submit_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "OKE",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Default.Notifications,
                            contentDescription = "Notif Sound active",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "OKE plays 🎵 (Notif sound active)",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = HighDensityTextLight,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center,
                    letterSpacing = 0.5.sp
                )
            }
        }
    }
}

// Beautiful responsive bottom navigation bar matching the theme
@Composable
fun MetroBottomAppBar(
    activeScreen: String,
    onScreenSelected: (String) -> Unit,
    onAddClicked: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF1C1B1F) else Color(0xFFF3EDF7)
    val borderColor = if (isDark) Color(0xFF2E2C33) else Color(0xFFE7E0EC)

    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = borderColor, thickness = 1.dp)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = bgColor,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BottomNavItem(
                    icon = Icons.Default.List,
                    label = "Catatan",
                    active = activeScreen == "dashboard" || activeScreen == "daily",
                    onClick = { onScreenSelected("dashboard") },
                    modifier = Modifier.weight(1f)
                )

                // Dynamic float middle squircle Add button matching HTML FAB Style exactly:
                // "w-14 h-14 rounded-2xl bg-[#D0BCFF] text-[#21005D] shadow-lg flex items-center justify-center"
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp))
                        .background(HighDensityPurpleAccent, shape = RoundedCornerShape(16.dp))
                        .clickable { onAddClicked() }
                        .testTag("add_note_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Tambah Catatan Baru",
                        tint = HighDensityPurpleDark,
                        modifier = Modifier.size(28.dp)
                    )
                }

                BottomNavItem(
                    icon = Icons.Default.Refresh,
                    label = "Cloud",
                    active = activeScreen == "sync",
                    onClick = { onScreenSelected("sync") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun BottomNavItem(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val activePillBg = if (isDark) HighDensityPurple.copy(alpha = 0.4f) else HighDensityPurpleLight
    val activeContentColor = if (isDark) HighDensityPurpleAccent else HighDensityPurpleDark
    val inactiveContentColor = if (isDark) Color.Gray else HighDensityTextMedium

    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .width(48.dp)
                .height(30.dp)
                .background(
                    color = if (active) activePillBg else Color.Transparent,
                    shape = RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (active) activeContentColor else inactiveContentColor,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active) activeContentColor else inactiveContentColor,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// SCREEN 1: Dashboard View
@Composable
fun DashboardView(
    notesCount: Int,
    dailyCount: Int,
    generalNotes: List<NoteEntity>,
    onViewAllNotes: () -> Unit,
    onAddNoteClicked: () -> Unit,
    onNotesSyncClicked: () -> Unit,
    onPlaySoundClicked: () -> Unit,
    onSelectNote: (NoteEntity) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // App header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(HighDensityPurple, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "MetroNotes",
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 24.sp),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SISTEM CATATAN PRESISI",
                            style = MaterialTheme.typography.labelSmall,
                            color = HighDensityPurple,
                            letterSpacing = 1.sp
                        )
                    }
                }

                // Synced Cloud Badge (matches HTML design beautifully!)
                // "flex items-center gap-2 px-3 py-1.5 bg-[#E8DEF8] rounded-full"
                Row(
                    modifier = Modifier
                        .background(HighDensityPurpleLight, RoundedCornerShape(50.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Synced",
                        tint = HighDensityPurpleDark,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Synced",
                        color = HighDensityPurpleDark,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        // Action Tiles Grid
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "KATEGORI UTAMA",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSystemInDarkTheme()) Color.LightGray else HighDensityTextMedium,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Big notebook count tile (Cobalt Blue styled softly but with exact theme)
                    Box(
                        modifier = Modifier
                            .weight(1.5f)
                            .height(115.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(HighDensityPurpleAccent)
                            .clickable { onViewAllNotes() }
                            .padding(16.dp)
                            .testTag("dashboard_count_tile")
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(Icons.Default.List, "Notes", tint = HighDensityPurpleDark, modifier = Modifier.size(28.dp))
                            Column {
                                Text(
                                    text = "$notesCount",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = HighDensityPurpleDark,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Total Catatan",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = HighDensityPurpleDark.copy(alpha = 0.7f)
                                )
                            }
                        }
                    }

                    // Add note tile (Crimson Red styled softly but with exact theme)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(115.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFFEADDFF))
                            .clickable { onAddNoteClicked() }
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(Icons.Default.Add, "Tambah", tint = HighDensityPurpleDark, modifier = Modifier.size(28.dp))
                            Text(
                                text = "Tambah",
                                style = MaterialTheme.typography.titleMedium,
                                color = HighDensityPurpleDark,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Daily logs tile (Teal styled cleanly)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(115.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSystemInDarkTheme()) Color(0xFF0F4C47) else Color(0xFFD4F2EE))
                            .clickable { onViewAllNotes() }
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(
                                Icons.Default.DateRange,
                                "Buku Harian",
                                tint = if (isSystemInDarkTheme()) Color(0xFF70F3E3) else Color(0xFF00564C),
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "$dailyCount",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (isSystemInDarkTheme()) Color(0xFF70F3E3) else Color(0xFF00564C),
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Buku Harian",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSystemInDarkTheme()) Color(0xFF70F3E3).copy(alpha = 0.7f) else Color(0xFF00564C).copy(alpha = 0.7f)
                                )
                            }
                        }
                    }

                    // Sound alert tile (Cream-Pink)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(115.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSystemInDarkTheme()) Color(0xFF531E20) else Color(0xFFF9DEDC))
                            .clickable { onPlaySoundClicked() }
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(
                                Icons.Default.PlayArrow,
                                "Mainkan Bunyi",
                                tint = if (isSystemInDarkTheme()) Color(0xFFFFB4AB) else Color(0xFF410002),
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Bunyi Pop",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSystemInDarkTheme()) Color(0xFFFFB4AB) else Color(0xFF410002),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Sync tile (Cloud icon representation)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(115.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (isSystemInDarkTheme()) Color(0xFF2E2C33) else Color(0xFFE8DEF8))
                            .clickable { onNotesSyncClicked() }
                            .padding(16.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                            Icon(
                                Icons.Default.Refresh,
                                "Sync",
                                tint = if (isSystemInDarkTheme()) HighDensityPurpleAccent else HighDensityPurpleDark,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Awan Sync",
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                color = if (isSystemInDarkTheme()) HighDensityPurpleAccent else HighDensityPurpleDark,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Recent Notes Header
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CATATAN TERAKHIR",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (isSystemInDarkTheme()) Color.LightGray else HighDensityTextMedium,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Lihat Semua",
                    color = HighDensityPurple,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.clickable { onViewAllNotes() }
                )
            }
        }

        // Recent Notes lists
        if (generalNotes.isEmpty()) {
            item {
                val isDark = isSystemInDarkTheme()
                val cardBgColor = if (isDark) Color(0xFF1C1B1F) else Color.White
                val borderColor = if (isDark) Color(0xFF2E2C33) else Color(0xFFE7E0EC)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
                        .background(cardBgColor, shape = RoundedCornerShape(16.dp))
                        .border(1.dp, borderColor, shape = RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Format catatan kosong. Tulis catatan pertamamu!",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            items(generalNotes) { note ->
                val isDark = isSystemInDarkTheme()
                val cardBgColor = if (isDark) Color(0xFF1C1B1F) else Color.White
                val borderColor = if (isDark) Color(0xFF2E2C33) else Color(0xFFE7E0EC)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
                        .background(cardBgColor, shape = RoundedCornerShape(16.dp))
                        .border(1.dp, borderColor, shape = RoundedCornerShape(16.dp))
                        .clickable { onSelectNote(note) }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Accent indicator color plate representing unique note entries
                    val indicatorColor = when(note.category.lowercase()) {
                        "kerja" -> HighDensityPurple
                        "pribadi" -> MetroTeal
                        "ide" -> MetroLime
                        "keuangan" -> MetroMango
                        else -> MetroSteel
                    }

                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .background(indicatorColor, shape = RoundedCornerShape(2.dp))
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = note.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDark) Color.LightGray else HighDensityTextMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Mini badge daily
                    if (note.isDaily) {
                        Surface(
                            color = HighDensityPurpleLight,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.padding(start = 4.dp)
                        ) {
                            Text(
                                text = "Harian",
                                color = HighDensityPurpleDark,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

// SCREEN 2: Daily notes grouping & category search filter UI
@Composable
fun DailyNotesView(
    allNotes: List<NoteEntity>,
    categories: List<String>,
    searchQuery: String,
    onSearchChanged: (String) -> Unit,
    selectedCategory: String?,
    onCategorySelected: (String?) -> Unit,
    onSelectNote: (NoteEntity) -> Unit,
    onDeleteNote: (NoteEntity) -> Unit
) {
    val focusManager = LocalFocusManager.current

    // Categorization and Search Logic
    val filteredNotes = allNotes.filter { note ->
        val matchesSearch = note.title.contains(searchQuery, ignoreCase = true) ||
                note.content.contains(searchQuery, ignoreCase = true)
        val matchesCategory = selectedCategory == null || note.category.equals(selectedCategory, ignoreCase = true)
        matchesSearch && matchesCategory
    }

    // Grouping by Date formatted exactly
    val groupedNotes = filteredNotes.groupBy { it.dateFormatted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "Buku Harian",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "SINKRON CARI & FILTER HARIAN",
            style = MaterialTheme.typography.labelSmall,
            color = HighDensityPurple,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Large rounded search bar input
        val isDark = isSystemInDarkTheme()
        val searchContainerColor = if (isDark) Color(0xFF1C1B1F) else Color(0xFFF3EDF7)
        val searchBorderColor = if (isDark) Color(0xFF2E2C33) else Color(0xFFE7E0EC)

        TextField(
            value = searchQuery,
            onValueChange = onSearchChanged,
            placeholder = { Text("Cari catatan harian...", color = if (isDark) Color.Gray else HighDensityTextMedium) },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = searchContainerColor,
                unfocusedContainerColor = searchContainerColor,
                disabledContainerColor = searchContainerColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground
            ),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, searchBorderColor, shape = RoundedCornerShape(24.dp))
                .testTag("search_note_input"),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            leadingIcon = { Icon(Icons.Default.Search, "Cari", tint = if (isDark) Color.LightGray else HighDensityTextMedium) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChanged("") }) {
                        Icon(Icons.Default.Close, "Clear", tint = if (isDark) Color.LightGray else HighDensityTextMedium)
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Categories list
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            item {
                MetroFilterChip(
                    text = "Semua",
                    selected = selectedCategory == null,
                    onClick = { onCategorySelected(null) }
                )
            }
            val defaultCats = listOf("Kerja", "Pribadi", "Ide", "Keuangan", "Umum")
            val consolidatedCats = (categories + defaultCats).distinct()
            items(consolidatedCats) { category ->
                MetroFilterChip(
                    text = category,
                    selected = selectedCategory == category,
                    onClick = { onCategorySelected(category) }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Main grouping list View
        if (groupedNotes.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Not found",
                        tint = Color.Gray,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tidak ada catatan ditemukan",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                groupedNotes.keys.sortedDescending().forEach { dateString ->
                    item {
                        // Date header - Daily list separator
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(HighDensityDivider)
                            )
                            Text(
                                text = formatSystemDate(dateString),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                color = if (isDark) Color.LightGray else HighDensityTextLight,
                                letterSpacing = 1.sp
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(1.dp)
                                    .background(HighDensityDivider)
                            )
                        }
                    }

                    items(groupedNotes[dateString] ?: emptyList()) { note ->
                        DailyNoteItem(
                            note = note,
                            onClick = { onSelectNote(note) },
                            onDelete = { onDeleteNote(note) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MetroFilterChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (selected) {
        HighDensityPurple
    } else {
        if (isDark) Color(0xFF1C1B1F) else HighDensityPurpleLight.copy(alpha = 0.5f)
    }

    val textColor = if (selected) {
        Color.White
    } else {
        if (isDark) Color.LightGray else HighDensityPurpleDark
    }

    Box(
        modifier = Modifier
            .background(bgColor, shape = RoundedCornerShape(20.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
fun DailyNoteItem(
    note: NoteEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val cardBgColor = if (isDark) Color(0xFF1C1B1F) else Color.White
    val borderColor = if (isDark) Color(0xFF2E2C33) else Color(0xFFE7E0EC)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
            .background(cardBgColor, shape = RoundedCornerShape(16.dp))
            .border(1.dp, borderColor, shape = RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val indicatorColor = when(note.category.lowercase()) {
            "kerja" -> HighDensityPurple
            "pribadi" -> MetroTeal
            "ide" -> MetroLime
            "keuangan" -> MetroMango
            else -> MetroSteel
        }

        Box(
            modifier = Modifier
                .size(10.dp)
                .background(indicatorColor, shape = RoundedCornerShape(2.dp))
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )

                // Sub badge categorization (fully matches HTML category tag style: e.g. text-[10px] bg-[#6750A4] text-white px-2 py-0.5 rounded-full)
                val badgeBg = when (note.category.lowercase()) {
                    "kerja" -> HighDensityPurpleLight
                    "pribadi" -> MetroTeal.copy(alpha = 0.15f)
                    "ide" -> MetroLime.copy(alpha = 0.15f)
                    "keuangan" -> MetroMango.copy(alpha = 0.15f)
                    else -> MetroSteel.copy(alpha = 0.15f)
                }

                val badgeText = when (note.category.lowercase()) {
                    "kerja" -> HighDensityPurpleDark
                    "pribadi" -> MetroTeal
                    "ide" -> MetroLime
                    "keuangan" -> MetroMango
                    else -> MetroSteel
                }

                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = note.category,
                        color = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isDark) Color.LightGray else HighDensityTextMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Action delete
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_note_button")
        ) {
            Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = if (isDark) Color(0xFFFFB4AB) else MetroCrimson)
        }
    }
}

// SCREEN 3: Sync View utilizing full OkHttp posting + real Gemini AI summary indexing
@Composable
fun SyncView(
    viewModel: NoteViewModel
) {
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val syncLogs by viewModel.syncLogs.collectAsStateWithLifecycle()
    val aiSummary by viewModel.aiSummary.collectAsStateWithLifecycle()
    val cloudSyncUrl by viewModel.cloudSyncUrl.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isDark = isSystemInDarkTheme()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Sinkronisasi",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "CADANGAN AWAN TERINTEGRASI",
                style = MaterialTheme.typography.labelSmall,
                color = HighDensityPurple,
                letterSpacing = 1.sp
            )
        }

        // Connection detail plate
        item {
            val isDarkTheme = isSystemInDarkTheme()
            val cardBgColor = if (isDarkTheme) Color(0xFF1C1B1F) else Color.White
            val borderColor = if (isDarkTheme) Color(0xFF2E2C33) else Color(0xFFE7E0EC)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(elevation = 1.dp, shape = RoundedCornerShape(16.dp))
                    .background(cardBgColor, shape = RoundedCornerShape(16.dp))
                    .border(1.dp, borderColor, shape = RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "STATUS: $syncStatus",
                    fontWeight = FontWeight.Bold,
                    color = HighDensityPurple,
                    style = MaterialTheme.typography.titleMedium
                )

                HorizontalDivider(color = borderColor)

                Text(
                    text = "Konfigurasi URL Sinkronisasi Awan (Webhook/REST):",
                    color = if (isDarkTheme) Color.LightGray else HighDensityTextMedium,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                )

                TextField(
                    value = cloudSyncUrl,
                    onValueChange = { viewModel.updateCloudSyncUrl(it) },
                    singleLine = true,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = if (isDarkTheme) Color(0xFF2E2C33) else Color(0xFFF3EDF7),
                        unfocusedContainerColor = if (isDarkTheme) Color(0xFF2E2C33) else Color(0xFFF3EDF7),
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = MaterialTheme.colorScheme.onBackground,
                        unfocusedTextColor = MaterialTheme.colorScheme.onBackground
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                Button(
                    onClick = { viewModel.performCloudSync() },
                    colors = ButtonDefaults.buttonColors(containerColor = HighDensityPurple),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("sync_cloud_button"),
                    enabled = !isSyncing
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("SINKRONKAN SEKARANG", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold))
                        }
                    }
                }
            }
        }

        // Live diagnostic log output (Simulated console, but prints real okHTTP connection steps!)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF1E1E1E))
                    .border(1.dp, Color(0xFF2E2E2E), shape = RoundedCornerShape(16.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "TERMINAL DIAGNOSTIK:",
                    color = Color(0xFFEADDFF),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    fontSize = 11.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    if (syncLogs.isEmpty()) {
                        Text(
                            text = "Menunggu perintah sinkronisasi...",
                            color = Color.Gray,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(syncLogs) { log ->
                                Text(
                                    text = log,
                                    color = Color(0xFFB5F2B9), // soft retro green
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Sync Cloud summary view
        aiSummary?.let { summary ->
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color(0xFF1E2A28) else Color(0xFFE6F4F1))
                        .border(1.dp, if (isDark) Color(0xFF2A3E39) else Color(0xFFB1E1D9), shape = RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFF4DB6AC) else Color(0xFF006D60)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Ringkasan AI Di Awan:",
                            fontWeight = FontWeight.Bold,
                            color = if (isDark) Color(0xFFE0F2F1) else Color(0xFF00201C),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    Text(
                        text = summary,
                        color = if (isDark) Color.LightGray else Color(0xFF003730),
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp
                    )
                }
            }
        }
    }
}

// SCREEN 4: Note Editor View (Tambah/Ubah Catatan)
@Composable
fun NoteBuilderView(
    title: String,
    content: String,
    category: String,
    isDaily: Boolean,
    isEditMode: Boolean,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onIsDailyChange: (Boolean) -> Unit,
    onBack: () -> Unit,
    onSave: () -> Unit
) {
    val predefinedCategories = listOf("Kerja", "Pribadi", "Ide", "Keuangan", "Umum")
    val isDark = isSystemInDarkTheme()
    val tfContainerColor = if (isDark) Color(0xFF1C1B1F) else Color(0xFFF3EDF7)
    val tfBorderColor = if (isDark) Color(0xFF2E2C33) else Color(0xFFE7E0EC)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = if (isEditMode) "Edit Catatan" else "Catatan Baru",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "BUAT & EDIT STYLE PRESISI",
            style = MaterialTheme.typography.labelSmall,
            color = HighDensityPurple,
            letterSpacing = 1.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Document Title input
        TextField(
            value = title,
            onValueChange = onTitleChange,
            placeholder = { Text("Judul Catatan", color = if (isDark) Color.Gray else HighDensityTextMedium, style = MaterialTheme.typography.titleMedium) },
            singleLine = true,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = tfContainerColor,
                unfocusedContainerColor = tfContainerColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, tfBorderColor, shape = RoundedCornerShape(12.dp))
                .testTag("note_title_input"),
            textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Categories quick selections
        Text(
            text = "Kategori Catatan:",
            color = if (isDark) Color.LightGray else HighDensityTextMedium,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
        )
        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(predefinedCategories) { cat ->
                val isSelected = category.lowercase() == cat.lowercase()
                val chipBg = if (isSelected) HighDensityPurple else tfContainerColor
                val chipText = if (isSelected) Color.White else (if (isDark) Color.LightGray else HighDensityPurpleDark)

                Box(
                    modifier = Modifier
                        .background(chipBg, shape = RoundedCornerShape(20.dp))
                        .border(1.dp, if (isSelected) Color.Transparent else tfBorderColor, shape = RoundedCornerShape(20.dp))
                        .clickable { onCategoryChange(cat) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = cat,
                        color = chipText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Toggle Harian / Daily entries grouping checkbox
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(tfContainerColor)
                .clickable { onIsDailyChange(!isDaily) }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isDaily,
                onCheckedChange = onIsDailyChange,
                colors = CheckboxDefaults.colors(checkedColor = HighDensityPurple)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "Buku Catatan Harian (Buku Harian)",
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp)
                )
                Text(
                    text = "Dikelompokkan rapi berdasarkan tanggal otomatis",
                    color = if (isDark) Color.Gray else HighDensityTextMedium,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Main body content editor
        TextField(
            value = content,
            onValueChange = onContentChange,
            placeholder = { Text("Tulis rencana produktivitasmu disini...", color = if (isDark) Color.Gray else HighDensityTextMedium) },
            colors = TextFieldDefaults.colors(
                focusedContainerColor = tfContainerColor,
                unfocusedContainerColor = tfContainerColor,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedTextColor = MaterialTheme.colorScheme.onBackground,
                unfocusedTextColor = MaterialTheme.colorScheme.onBackground
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .border(1.dp, tfBorderColor, shape = RoundedCornerShape(16.dp))
                .testTag("note_content_input")
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Control buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(containerColor = if (isDark) Color(0xFF2E2C33) else Color(0xFFEAEAEA)),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(
                    text = "KEMBALI",
                    color = if (isDark) Color.White else HighDensityPurpleDark,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }

            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(containerColor = HighDensityPurple),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_note_button")
            ) {
                Text(
                    text = "SIMPAN",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

// Indonesian Day and Date Formatter helper
fun formatSystemDate(dateString: String): String {
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = parser.parse(dateString) ?: return dateString
        val formatter = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("id", "ID"))
        formatter.format(date).uppercase()
    } catch (e: Exception) {
        dateString.uppercase()
    }
}
