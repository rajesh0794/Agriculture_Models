package com.example.krishi_ai.features.crop.disease

import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.krishi_ai.ThemeViewModel
import com.example.krishi_ai.features.crop.common.SectionCard
import com.example.krishi_ai.features.crop.common.getCropColors
import com.example.krishi_ai.ui.theme.ProductSans
import com.example.krishi_ai.utils.TranslatedText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.*
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CropIdentificationPage(
    onBack: () -> Unit,
    themeViewModel: ThemeViewModel
) {
    val context = LocalContext.current
    val isDark = themeViewModel.darkMode
    val colors = getCropColors(isDark)
    val languageCode = themeViewModel.currentLanguageCode
    
    var imageUri by remember { mutableStateOf<Uri?>(null) }
    var result by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val httpClient = remember {
        OkHttpClient.Builder()
            .connectTimeout(60, TimeUnit.SECONDS)
            .readTimeout(120, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            imageUri = uri
            result = ""
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { TranslatedText("AI Crop Identifier", languageCode, fontWeight = FontWeight.Bold, fontFamily = ProductSans) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.GreenDark,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                )
            )
        },
        containerColor = colors.BgSurface
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // ── Main Interaction Section ────────────────────────────────────
            SectionCard(title = "📸 Upload Photo", colors = colors, languageCode = languageCode) {
                TranslatedText(
                    "Select a clear photo of your crop to identify its variety and health status.",
                    languageCode,
                    fontSize = 13.sp,
                    color = colors.TextSecondary,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Upload Box
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.GreenSoft)
                        .border(2.dp, colors.GreenLight.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .clickable { launcher.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (imageUri != null) {
                        AsyncImage(
                            model = imageUri,
                            contentDescription = "Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Surface(
                            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                            color = Color.Black.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            TranslatedText("Change", languageCode, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), fontSize = 11.sp)
                        }
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, tint = colors.GreenMid, modifier = Modifier.size(48.dp))
                            Spacer(Modifier.height(8.dp))
                            TranslatedText("Tap to select image", languageCode, color = colors.GreenDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Action Buttons
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { 
                            if (imageUri == null) {
                                Toast.makeText(context, "Upload an image first.", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            loading = true
                            scope.launch {
                                val res = performIdentification(imageUri!!, httpClient, context)
                                result = res
                                loading = false
                                saveToFirebase(res)
                            }
                        },
                        modifier = Modifier.weight(2f).height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.GreenMid),
                        enabled = !loading
                    ) {
                        if (loading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            TranslatedText("Analyzing...", languageCode, fontWeight = FontWeight.Bold)
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            TranslatedText("Identify Crop", languageCode, fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = { imageUri = null; result = "" },
                        modifier = Modifier.weight(1f).height(52.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.GreenLight)
                    ) {
                        TranslatedText("Clear", languageCode, color = colors.GreenDark)
                    }
                }
            }

            // ── Result Section ──────────────────────────────────────────────
            if (result.isNotEmpty()) {
                SectionCard(title = "📝 Analysis Results", colors = colors, languageCode = languageCode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(colors.GreenSoft, RoundedCornerShape(12.dp))
                            .padding(16.dp)
                    ) {
                        TranslatedText(
                            text = result,
                            targetLanguageCode = languageCode,
                            lineHeight = 22.sp,
                            color = colors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    
                    Spacer(Modifier.height(16.dp))
                    TranslatedText(
                        "Note: AI predictions should be verified with local agricultural experts.",
                        languageCode,
                        fontSize = 11.sp,
                        color = colors.TextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

// ── Identification Logic ─────────────────────────────────────────────────────

private suspend fun performIdentification(uri: Uri, client: OkHttpClient, context: android.content.Context): String = withContext(Dispatchers.IO) {
    try {
        val inputStream: InputStream = context.contentResolver.openInputStream(uri) ?: return@withContext "❌ Could not open selected image."
        val bytes = inputStream.readBytes()
        inputStream.close()

        val base64Image = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)

        val contentTextObj = JSONObject().apply {
            put("type", "text")
            put("text", "You are an agricultural scientist. Identify the crop in this image. Give the crop name, visible characteristics, confidence, and a short next step. If it is not a crop or is unclear, say so plainly.")
        }
        val contentImageObj = JSONObject().apply {
            put("type", "image_url")
            put("image_url", JSONObject().put("url", "data:image/jpeg;base64,$base64Image"))
        }
        val contentArray = JSONArray().apply {
            put(contentTextObj)
            put(contentImageObj)
        }
        val messageObj = JSONObject().apply {
            put("role", "user")
            put("content", contentArray)
        }
        val messagesArray = JSONArray().apply {
            put(messageObj)
        }
        val jsonBody = JSONObject().apply {
            put("model", "google/gemini-2.5-flash")
            put("messages", messagesArray)
            put("max_tokens", 600)
        }

        val requestBody = jsonBody.toString().toRequestBody("application/json".toMediaTypeOrNull())

        val request = Request.Builder()
            .url("https://openrouter.ai/api/v1/chat/completions")
            .header("Authorization", "Bearer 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")
            .header("Content-Type", "application/json")
            .header("User-Agent", "Mozilla/5.0")
            .post(requestBody)
            .build()

        val response = client.newCall(request).execute()
        if (!response.isSuccessful) {
            return@withContext "❌ Server returned error code: ${response.code}"
        }
        val bodyString = response.body?.string() ?: return@withContext "❌ Received empty response from server."
        val choices = JSONObject(bodyString).getJSONArray("choices")
        if (choices.length() > 0) {
            choices.getJSONObject(0).getJSONObject("message").getString("content")
        } else {
            "❌ No analysis results returned."
        }
    } catch (e: Exception) {
        Log.e("CropID", "Error: ${e.message}", e)
        "❌ Error identifying crop: ${e.localizedMessage ?: "Unknown error"}"
    }
}

private fun saveToFirebase(res: String) {
    val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
    val data = hashMapOf(
        "result" to res,
        "timestamp" to FieldValue.serverTimestamp()
    )
    FirebaseFirestore.getInstance().collection("users").document(uid)
        .collection("activity_history").add(data)
}
