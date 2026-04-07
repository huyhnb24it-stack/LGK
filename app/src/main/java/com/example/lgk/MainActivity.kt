// using namespace std;
package com.example.lgk

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.UUID

// --- KHAI BÁO MÀU SẮC ---
val DarkBackground = Color(0xEE265C98)
val CardBackground = Color(0xEE245B94)
val PrimaryOrange = Color(0xFFF6E327)
val TextGray = Color(0xFFD1D8E0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    AuthWrapper(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}



enum class AppScreen { List, AddEdit }

// ==========================================
// HÀM HỖ TRỢ UPLOAD ẢNH LÊN IMGBB
// ==========================================
fun encodeImageToBase64(context: Context, uri: Uri): String {
    val inputStream = context.contentResolver.openInputStream(uri)
    val bytes = inputStream?.readBytes() ?: ByteArray(0)
    return android.util.Base64.encodeToString(bytes, android.util.Base64.DEFAULT)
}

suspend fun uploadToImgBB(context: Context, uri: Uri, apiKey: String): String? {
    return withContext(Dispatchers.IO) { // Chạy ở luồng nền để không làm đơ giao diện
        try {
            val base64Image = encodeImageToBase64(context, uri)
            val client = OkHttpClient()

            val requestBody = FormBody.Builder()
                .add("key", apiKey)
                .add("image", base64Image)
                .build()

            val request = Request.Builder()
                .url("https://api.imgbb.com/1/upload")
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            if (response.isSuccessful) {
                val responseBody = response.body?.string()
                val jsonObject = JSONObject(responseBody!!)
                val data = jsonObject.getJSONObject("data")
                return@withContext data.getString("url") // Trả về link ảnh thành công
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext null
    }
}

// ==========================================
// ĐIỀU HƯỚNG QUYỀN TRUY CẬP (LOGIN / MAIN APP)
// ==========================================
@Composable
fun AuthWrapper(modifier: Modifier = Modifier) {
    val auth = FirebaseAuth.getInstance()
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    if (currentUser == null) {
        LoginScreen(
            modifier = modifier,
            onAuthSuccess = { currentUser = auth.currentUser }
        )
    } else {
        // Truyền email của người dùng hiện tại vào NoteApp để phân quyền
        NoteApp(
            userEmail = currentUser?.email ?: "",
            modifier = modifier,
            onLogout = {
                auth.signOut()
                currentUser = null
            }
        )
    }
}

// ==========================================
// MÀN HÌNH ĐĂNG NHẬP
// ==========================================
@Composable
fun LoginScreen(modifier: Modifier = Modifier, onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("LOGIN", color = PrimaryOrange, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email", color = TextGray) },
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = PrimaryOrange, unfocusedBorderColor = TextGray
            )
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Mật khẩu", color = TextGray) },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = PrimaryOrange, unfocusedBorderColor = TextGray
            )
        )
        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                if (email.isNotBlank() && password.isNotBlank()) {
                    isLoading = true
                    auth.signInWithEmailAndPassword(email.trim(), password.trim())
                        .addOnCompleteListener { task ->
                            isLoading = false
                            if (task.isSuccessful) {
                                Toast.makeText(context, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
                                onAuthSuccess()
                            } else {
                                Toast.makeText(context, "Sai tài khoản hoặc mật khẩu!", Toast.LENGTH_SHORT).show()
                            }
                        }
                } else {
                    Toast.makeText(context, "Vui lòng nhập Email và Mật khẩu", Toast.LENGTH_SHORT).show()
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange),
            enabled = !isLoading
        ) {
            Text("ĐĂNG NHẬP")
        }
    }
}

// ==========================================
// ỨNG DỤNG CHÍNH (Xử lý Quyền Admin)
// ==========================================
@Composable
fun NoteApp(userEmail: String, modifier: Modifier = Modifier, onLogout: () -> Unit) {
    val db = FirebaseFirestore.getInstance()
    var currentScreen by remember { mutableStateOf(AppScreen.List) }
    var selectedNote by remember { mutableStateOf<Note?>(null) }
    var notes by remember { mutableStateOf<List<Note>>(emptyList()) }

    // Kiểm tra xem user hiện tại có phải là admin không
    val isAdmin = userEmail.equals("admin@gmail.com", ignoreCase = true)

    LaunchedEffect(Unit) {
        db.collection("notes").addSnapshotListener { snapshot, _ ->
            if (snapshot != null) {
                notes = snapshot.documents.mapNotNull { doc ->
                    val note = doc.toObject(Note::class.java)
                    note?.id = doc.id
                    note
                }
            }
        }
    }

    Crossfade(targetState = currentScreen, label = "") { screen ->
        when (screen) {
            AppScreen.List -> {
                ListScreen(
                    notes = notes,
                    isAdmin = isAdmin, // Truyền quyền admin xuống màn hình List
                    userEmail = userEmail,
                    onAddClick = { selectedNote = null; currentScreen = AppScreen.AddEdit },
                    onNoteClick = { note -> selectedNote = note; currentScreen = AppScreen.AddEdit },
                    onLogout = onLogout
                )
            }
            AppScreen.AddEdit -> {
                AddEditScreen(
                    note = selectedNote,
                    db = db,
                    onBack = { currentScreen = AppScreen.List }
                )
            }
        }
    }
}

// ==========================================
// MÀN HÌNH DANH SÁCH NOTE
// ==========================================
@Composable
fun ListScreen(
    notes: List<Note>,
    isAdmin: Boolean,
    userEmail: String,
    onAddClick: () -> Unit,
    onNoteClick: (Note) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current

    Box(modifier = Modifier.fillMaxSize().background(DarkBackground)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Hiển thị email đang đăng nhập để dễ nhận biết
                Text(text = userEmail, color = TextGray, fontSize = 12.sp)

                Row {
                    Text(text = "🔥 ", fontSize = 20.sp)
                    Text(text = "FlutterFire ", color = PrimaryOrange, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(text = "", color = PrimaryOrange, fontSize = 20.sp)
                }
                IconButton(onClick = onLogout) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Đăng xuất", tint = Color.Red)
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            ) {
                items(notes) { note ->
                    Card(
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(containerColor = CardBackground),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .clickable {
                                // LOGIC PHÂN QUYỀN: Bấm vào thẻ để sửa
                                if (isAdmin) {
                                    onNoteClick(note)
                                } else {
                                    Toast.makeText(context, "Chỉ admin mới có quyền chỉnh sửa!", Toast.LENGTH_SHORT).show()
                                }
                            }
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(text = note.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = note.decription, color = TextGray, fontSize = 14.sp)

                            if (note.file.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                AsyncImage(
                                    model = note.file,
                                    contentDescription = "Hình ảnh ImgBB",
                                    modifier = Modifier.height(150.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }
        }

        // Nút thêm (+) thì bất cứ tài khoản nào cũng bấm được
        FloatingActionButton(
            onClick = onAddClick,
            containerColor = PrimaryOrange,
            contentColor = Color.Black,
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Note")
        }
    }
}

// ==========================================
// MÀN HÌNH THÊM / SỬA NOTE
// ==========================================
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditScreen(note: Note?, db: FirebaseFirestore, onBack: () -> Unit) {
    val context = LocalContext.current
    val isEditMode = note != null

    var title by remember { mutableStateOf(note?.title ?: "") }
    var description by remember { mutableStateOf(note?.decription ?: "") }
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var isUploading by remember { mutableStateOf(false) }

    // Khai báo coroutineScope để chạy hàm upload ảnh ở luồng nền
    val coroutineScope = rememberCoroutineScope()

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? -> imageUri = uri }

    Column(modifier = Modifier.fillMaxSize().background(DarkBackground).padding(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp, top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
            }
            Row {
                Text(text = "🔥 ", fontSize = 18.sp)
                Text(text = "FlutterFire ", color = PrimaryOrange, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(text = "", color = PrimaryOrange, fontSize = 18.sp)
            }
            if (isEditMode) {
                IconButton(onClick = {
                    db.collection("notes").document(note!!.id).delete()
                    Toast.makeText(context, "Đã xóa!", Toast.LENGTH_SHORT).show()
                    onBack()
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFFF6B6B))
                }
            } else {
                Spacer(modifier = Modifier.width(48.dp))
            }
        }

        Text(text = "Title", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardBackground, unfocusedContainerColor = CardBackground,
                focusedBorderColor = PrimaryOrange, unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White
            )
        )

        Spacer(modifier = Modifier.height(24.dp))
        Text(text = "Description", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            modifier = Modifier.fillMaxWidth().height(150.dp),
            shape = RoundedCornerShape(8.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CardBackground, unfocusedContainerColor = CardBackground,
                focusedBorderColor = PrimaryOrange, unfocusedBorderColor = Color.Transparent,
                focusedTextColor = Color.White, unfocusedTextColor = Color.White
            )
        )

        Spacer(modifier = Modifier.height(24.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = "Image", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Button(
                onClick = { imagePickerLauncher.launch("image/*") },
                colors = ButtonDefaults.buttonColors(containerColor = CardBackground)
            ) {
                Text(if (imageUri != null) "Đã chọn ảnh mới" else "Chọn ảnh")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        if (isEditMode && note!!.file.isNotEmpty() && imageUri == null) {
            AsyncImage(
                model = note.file,
                contentDescription = "Hình ảnh ImgBB",
                modifier = Modifier.height(120.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        Button(
            enabled = !isUploading && title.isNotBlank(),
            onClick = {
                isUploading = true
                val onSaveToDb = { finalImageUrl: String ->
                    val newNote = Note(id = note?.id ?: "", title = title, decription = description, file = finalImageUrl)
                    if (isEditMode) {
                        db.collection("notes").document(note!!.id).set(newNote)
                        Toast.makeText(context, "Cập nhật thành công!", Toast.LENGTH_SHORT).show()
                    } else {
                        db.collection("notes").add(newNote)
                        Toast.makeText(context, "Thêm thành công!", Toast.LENGTH_SHORT).show()
                    }
                    isUploading = false
                    onBack()
                }

                if (imageUri != null) {
                    // Chạy ngầm việc upload ảnh lên ImgBB bằng Coroutine
                    coroutineScope.launch {
                        // TODO: Thay "MÃ_API_KEY_CỦA_BẠN" bằng API Key thật của bạn lấy từ trang ImgBB
                        val imgUrl = uploadToImgBB(context, imageUri!!, "8faa1fc4cff6cea2808515f567c6c021")

                        if (imgUrl != null) {
                            onSaveToDb(imgUrl) // Upload ảnh thành công, bắt đầu lưu Firestore
                        } else {
                            isUploading = false
                            Toast.makeText(context, "Lỗi tải ảnh lên ImgBB!", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    onSaveToDb(note?.file ?: "") // Nếu không chọn ảnh mới, giữ nguyên ảnh cũ
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryOrange, contentColor = Color.Black)
        ) {
            Text(
                text = if (isUploading) "SAVING..." else if (isEditMode) "UPDATE ITEM" else "ADD ITEM",
                fontWeight = FontWeight.Bold, fontSize = 16.sp
            )
        }
    }
}