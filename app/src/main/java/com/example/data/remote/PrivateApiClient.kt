package com.example.data.remote

import com.example.BuildConfig
import com.example.domain.model.CoinServerConfig
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.StoreSettings
import com.example.domain.model.UserAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

data class AuthApiResult(
    val token: String = "",
    val user: UserAccount,
    val storeSettings: StoreSettings? = null,
    val coinPhone: String = "",
    val message: String = "",
    val requiresVerification: Boolean = false,
    val isVerified: Boolean = true
)

class PrivateApiException(
    val statusCode: Int,
    override val message: String,
    val body: String = ""
) : IOException(message)

object PrivateApiClient {

    const val DEFAULT_API_BASE_URL = "https://mahika.mitraweb.it/kasirku"
    const val STORAGE_BUCKET_IMAGES = "kasir-images"

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val jpegMediaType = "image/jpeg".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    fun resolveDefaultBaseUrl(): String {
        val fromEnv = BuildConfig.VITE_API_BASE_URL.ifBlank { BuildConfig.API_BASE_URL }.trim().trimEnd('/')
        return if (fromEnv.startsWith("https://")) fromEnv else DEFAULT_API_BASE_URL
    }

    fun normalizeBaseUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim().trimEnd('/')
        if (trimmed.isBlank()) return resolveDefaultBaseUrl()
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        var cleaned = withScheme.replace(Regex("(?<!:)/{2,}"), "/").trimEnd('/')
        while (true) {
            val lower = cleaned.lowercase()
            cleaned = when {
                lower.endsWith("/api/index.php") -> cleaned.dropLast("/api/index.php".length).trimEnd('/')
                lower.endsWith("/index.php") -> cleaned.dropLast("/index.php".length).trimEnd('/')
                lower.endsWith("/api") -> cleaned.dropLast("/api".length).trimEnd('/')
                else -> return cleaned.ifBlank { resolveDefaultBaseUrl() }
            }
        }
    }

    fun buildDatabaseTag(baseUrl: String): String {
        val clean = normalizeBaseUrl(baseUrl)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .ifBlank { "mahika.mitraweb.it" }
        return "HOSTING:$clean"
    }

    fun isMissingOptionalResourceError(err: Throwable?): Boolean {
        val e = err as? PrivateApiException ?: return false
        if (e.statusCode == 404 || e.statusCode == 501) return true
        val lower = (e.message + " " + e.body).lowercase()
        return "unknown table" in lower || "doesn't exist" in lower || "route not found" in lower
    }

    fun isVerificationRequiredError(err: Throwable?): Boolean {
        val e = err as? PrivateApiException ?: return false
        if (e.statusCode != 403) return false
        val lower = (e.body + " " + e.message).lowercase()
        return "needs_verification" in lower ||
            "belum diverifikasi" in lower ||
            "\"is_verified\":false" in lower
    }

    fun extractVerificationEmail(err: Throwable?): String {
        val e = err as? PrivateApiException ?: return ""
        val clean = e.body.trim()
        if (!clean.startsWith("{")) return ""
        val fromJson = runCatching { JSONObject(clean).optString("email").trim() }.getOrDefault("")
        if (fromJson.isNotBlank()) return fromJson
        val regex = Regex(""""email"\s*:\s*"([^"]+)"""")
        return regex.find(clean)?.groupValues?.getOrNull(1).orEmpty().trim()
    }

    private fun looksLikeHtml(raw: String): Boolean {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        return trimmed.startsWith("<") ||
            "<html" in lower ||
            "<!doctype" in lower ||
            "<head" in lower ||
            "<body" in lower
    }

    fun extractReadableError(err: Throwable?): String {
        if (err == null) return "Kesalahan tidak diketahui"
        if (err is PrivateApiException) {
            if (looksLikeHtml(err.body)) {
                return "URL server mengembalikan halaman HTML (${err.statusCode} Not Found), bukan JSON API. Periksa URL Server Hosting (misal: https://mahika.mitraweb.it/kasirku)."
            }
            val parsedMsg = parseErrorMessageFromBody(err.body)
            if (parsedMsg.isNotBlank()) {
                if ((err.statusCode == 401 || err.statusCode == 403) && "x-client-key" in parsedMsg.lowercase()) {
                    return "$parsedMsg (HTTP ${err.statusCode}) Samakan nilainya di Pengaturan Server & Client Key atau api_client_key di api/config.php."
                }
                return parsedMsg
            }
            return when (err.statusCode) {
                401 -> "Sesi tidak valid atau kredensial salah. Silakan login ulang."
                403 -> "Akses ditolak server hosting (403 Forbidden). Periksa X-Client-Key atau status verifikasi akun Anda."
                404 -> "Endpoint server tidak ditemukan (404 Not Found). Pastikan URL Server mengarah ke https://mahika.mitraweb.it/kasirku."
                409 -> "Data sudah terdaftar di server (konflik duplikat)."
                422 -> "Data yang dikirim tidak valid. Periksa kembali isian Anda."
                in 500..599 -> "Server hosting mahika.mitraweb.it sedang mengalami gangguan (${err.statusCode})."
                else -> err.message
            }
        }
        if (err is UnknownHostException) {
            return "Domain server mahika.mitraweb.it tidak dapat dijangkau. Periksa koneksi internet Anda."
        }
        if (err is SocketTimeoutException) {
            return "Koneksi ke server hosting timeout. Silakan coba lagi."
        }
        if (err is IOException) {
            return err.message?.takeIf { it.isNotBlank() } ?: "Gangguan jaringan ke server hosting."
        }
        return err.message?.takeIf { it.isNotBlank() } ?: err.javaClass.simpleName
    }

    private fun parseErrorMessageFromBody(body: String): String {
        val clean = body.trim()
        if (!clean.startsWith("{")) return ""
        val fromJson = runCatching {
            val obj = JSONObject(clean)
            obj.optString("message").orEmpty().ifBlank {
                obj.optString("error").orEmpty().ifBlank { obj.optString("detail").orEmpty() }
            }
        }.getOrDefault("")
        if (fromJson.isNotBlank()) return fromJson
        val regex = Regex(""""(?:message|error|detail)"\s*:\s*"([^"]+)"""")
        return regex.find(clean)?.groupValues?.getOrNull(1).orEmpty()
    }

    fun sanitizeClientKey(raw: String?): String {
        val trimmed = raw.orEmpty().trim()
        if (trimmed.equals("CONFIGURE_IN_SECRETS_PANEL", ignoreCase = true) ||
            trimmed.equals("CONFIG_IN_SECRETS_PANEL", ignoreCase = true)
        ) {
            return ""
        }
        return trimmed
    }

    private fun buildRequestBuilder(
        url: String,
        authToken: String = "",
        clientKey: String = ""
    ): Request.Builder {
        val envKey = sanitizeClientKey(BuildConfig.API_CLIENT_KEY)
        val effectiveKey = sanitizeClientKey(clientKey).ifBlank { envKey }
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("X-Server-Code", CoinServerConfig().serverCode)
            .header("X-App-Signature", CoinServerConfig().clientAccessKey)
        if (effectiveKey.isNotBlank()) {
            builder.header("X-Client-Key", effectiveKey)
        }
        if (authToken.isNotBlank()) {
            builder.header("Authorization", "Bearer ${authToken.trim()}")
        }
        return builder
    }

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        httpClient.newCall(request).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                if (looksLikeHtml(raw)) {
                    throw PrivateApiException(
                        statusCode = resp.code,
                        message = "Server mengembalikan halaman HTML (${resp.code} Not Found), bukan JSON API. Periksa URL Server Hosting Anda.",
                        body = raw
                    )
                }
                val parsed = parseErrorMessageFromBody(raw)
                throw PrivateApiException(
                    statusCode = resp.code,
                    message = parsed.ifBlank { "HTTP ${resp.code}: ${resp.message}" },
                    body = raw
                )
            }
            if (looksLikeHtml(raw)) {
                throw PrivateApiException(
                    statusCode = 404,
                    message = "Server mengembalikan halaman HTML bukan JSON API. Pastikan URL mengarah ke https://mahika.mitraweb.it/kasirku dan .htaccess aktif.",
                    body = raw
                )
            }
            raw
        }
    }

    suspend fun pingServer(
        baseUrl: String = resolveDefaultBaseUrl(),
        clientKey: String = ""
    ): Long = withContext(Dispatchers.IO) {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val start = System.currentTimeMillis()
        val req = buildRequestBuilder("$cleanUrl/api/health?check_key=1", clientKey = clientKey)
            .get()
            .build()
        val raw = execute(req)
        val json = runCatching { JSONObject(raw) }.getOrNull()
        if (json == null || !json.optBoolean("ok", true)) {
            throw PrivateApiException(
                statusCode = 404,
                message = "Respon health server bukan JSON KasirKu yang valid.",
                body = raw
            )
        }
        (System.currentTimeMillis() - start).coerceAtLeast(1L)
    }

    suspend fun testConnection(
        baseUrl: String = resolveDefaultBaseUrl(),
        authToken: String = "",
        clientKey: String = ""
    ): Boolean {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val req = buildRequestBuilder("$cleanUrl/api/health?check_key=1", authToken = authToken, clientKey = clientKey)
            .get()
            .build()
        execute(req)
        return true
    }

    suspend fun sendRegistrationOtp(
        baseUrl: String,
        email: String,
        phone: String,
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("phone", PhoneNormalizer.normalize628(phone).ifBlank { phone.trim() })
            put("no_telepon", PhoneNormalizer.normalize08OrNull(phone) ?: phone.trim())
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/send-otp", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching {
            JSONObject(raw).optString("message")
        }.getOrDefault("").ifBlank { "Kode verifikasi OTP 6 digit berhasil dikirim ke email." }
    }

    suspend fun resendOtp(
        baseUrl: String,
        email: String,
        phone: String = "",
        clientKey: String = ""
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("email", email.trim())
            if (phone.isNotBlank()) {
                put("phone", PhoneNormalizer.normalize628(phone).ifBlank { phone.trim() })
                put("no_telepon", PhoneNormalizer.normalize08OrNull(phone) ?: phone.trim())
            }
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/resend-otp", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return runCatching {
            JSONObject(raw).optString("message")
        }.getOrDefault("").ifBlank { "Kode OTP 6 digit baru telah dikirim ulang ke email Anda." }
    }

    suspend fun verifyRegistrationOtp(
        baseUrl: String,
        email: String,
        otpCode: String,
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("email", email.trim())
            put("otp_code", otpCode.filter(Char::isDigit).take(6))
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/verify-otp", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = email.trim(), fallbackPhone = "")
    }

    suspend fun registerAccount(
        baseUrl: String,
        name: String,
        storeName: String,
        email: String,
        phone: String,
        password: String,
        otpCode: String = "",
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val norm628 = PhoneNormalizer.normalize628(phone)
        val norm08 = PhoneNormalizer.normalize08OrNull(phone).orEmpty()
        val payload = JSONObject().apply {
            put("name", name.trim())
            put("nama", name.trim())
            put("store_name", storeName.trim())
            put("nama_warung", storeName.trim())
            put("email", email.trim())
            put("phone", norm628.ifBlank { phone.trim() })
            put("no_telepon", norm628.ifBlank { phone.trim() })
            put("phone_local", norm08)
            put("password", password)
            if (otpCode.isNotBlank()) {
                put("otp_code", otpCode.trim())
            }
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/register", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = email.trim(), fallbackPhone = norm628.ifBlank { phone.trim() })
    }

    suspend fun login(
        baseUrl: String,
        identifier: String,
        password: String,
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("identifier", identifier.trim())
            put("username", identifier.trim())
            put("password", password)
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/login", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = identifier.trim(), fallbackPhone = "")
    }

    suspend fun loginCashierToken(
        baseUrl: String,
        tokenKasir: String,
        clientKey: String = ""
    ): AuthApiResult {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("token_kasir", tokenKasir.trim())
        }
        val req = buildRequestBuilder("$cleanUrl/api/auth/kasir-login", clientKey = clientKey)
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()
        val raw = execute(req)
        return parseAuthApiResult(raw, fallbackEmail = "", fallbackPhone = "")
    }

    private fun parseAuthApiResult(
        raw: String,
        fallbackEmail: String,
        fallbackPhone: String
    ): AuthApiResult {
        val root = JSONObject(raw)
        val dataObj = root.optJSONObject("data") ?: root
        val token = dataObj.optString("token")
            .ifBlank { root.optString("token") }
            .ifBlank { dataObj.optString("access_token") }
        val userObj = dataObj.optJSONObject("user")
            ?: root.optJSONObject("user")
            ?: dataObj
        val user = UserAccount(
            id = userObj.optString("id").ifBlank { "USR-ADMIN" },
            nama = com.example.domain.model.sanitizeDefaultOwnerName(
                userObj.optString("nama").ifBlank { userObj.optString("name", "") }
            ),
            username = userObj.optString("username").ifBlank { fallbackEmail },
            password = userObj.optString("password", ""),
            role = userObj.optString("role", "Admin"),
            email = userObj.optString("email").ifBlank { fallbackEmail },
            fotoUrl = userObj.optString("foto_url").ifBlank { userObj.optString("avatar_url") },
            noTelepon = userObj.optString("no_telepon").ifBlank {
                userObj.optString("phone").ifBlank { fallbackPhone }
            },
            tokenKasir = userObj.optString("token_kasir")
        )
        val storeObj = dataObj.optJSONObject("store_settings") ?: root.optJSONObject("store_settings")
        val store = storeObj?.let { s ->
            StoreSettings(
                namaWarung = s.optString("nama_warung").ifBlank { s.optString("store_name", "Kasir KU") },
                alamat = s.optString("alamat"),
                noTelepon = s.optString("no_telepon").ifBlank { s.optString("phone") },
                catatanStruk = s.optString("catatan_struk", "Terima kasih telah berbelanja!"),
                logoUrl = s.optString("logo_url"),
                printerModul = s.optString("printer_modul", "v1"),
                printerTipe = s.optString("printer_tipe", "Bluetooth"),
                kertasUkuran = s.optString("kertas_ukuran", "58mm"),
                tampilAlamat = s.optBoolean("tampil_alamat", true),
                tampilTelp = s.optBoolean("tampil_telp", true),
                tampilLogo = s.optBoolean("tampil_logo", true),
                serviceFeeEnabled = s.optBoolean("service_fee_enabled", false),
                serviceFeeName = s.optString("service_fee_name", "Biaya Layanan"),
                serviceFeeType = s.optString("service_fee_type", "NOMINAL"),
                serviceFeeValue = s.optLong("service_fee_value", 0L),
                taxEnabled = s.optBoolean("tax_enabled", false),
                taxName = s.optString("tax_name", "Pajak"),
                taxPercent = s.optDouble("tax_percent", 0.0)
            )
        }
        val coinPhone = dataObj.optString("coin_phone")
            .ifBlank { root.optString("coin_phone") }
            .ifBlank { PhoneNormalizer.normalize08OrNull(user.noTelepon).orEmpty() }
        val message = root.optString("message").ifBlank { dataObj.optString("message") }
        val requiresVerification = root.optBoolean("requires_verification", dataObj.optBoolean("requires_verification", false))
        val isVerified = root.optBoolean("is_verified", dataObj.optBoolean("is_verified", !requiresVerification))
        return AuthApiResult(
            token = token,
            user = user,
            storeSettings = store,
            coinPhone = coinPhone,
            message = message,
            requiresVerification = requiresVerification,
            isVerified = isVerified
        )
    }

    suspend fun fetchTable(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String,
        updatedAfterMs: Long? = null
    ): List<JSONObject> {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val query = if (updatedAfterMs != null && updatedAfterMs > 0L) {
            "?updated_after_ms=$updatedAfterMs"
        } else {
            ""
        }
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/sync/$table$query",
            authToken = authToken,
            clientKey = clientKey
        ).get().build()
        val raw = execute(req).trim()
        if (raw.isEmpty()) return emptyList()
        val array = when {
            raw.startsWith("[") -> JSONArray(raw)
            raw.startsWith("{") -> {
                val obj = JSONObject(raw)
                obj.optJSONArray("rows")
                    ?: obj.optJSONArray("data")
                    ?: obj.optJSONArray("items")
                    ?: JSONArray()
            }
            else -> JSONArray()
        }
        return List(array.length()) { idx -> array.optJSONObject(idx) }.filterNotNull()
    }

    suspend fun upsertRows(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String,
        rows: List<JSONObject>
    ): Int {
        if (rows.isEmpty()) return 0
        val cleanUrl = normalizeBaseUrl(baseUrl)
        var total = 0
        rows.chunked(150).forEach { chunk ->
            val payload = JSONObject().apply {
                put("rows", JSONArray(chunk))
            }
            val req = buildRequestBuilder(
                url = "$cleanUrl/api/sync/$table/upsert",
                authToken = authToken,
                clientKey = clientKey
            ).post(payload.toString().toRequestBody(jsonMediaType)).build()
            execute(req)
            total += chunk.size
        }
        return total
    }

    suspend fun deleteByIds(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String,
        idColumn: String,
        ids: Collection<String>
    ) {
        val cleanIds = ids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (cleanIds.isEmpty()) return
        val cleanUrl = normalizeBaseUrl(baseUrl)
        cleanIds.chunked(150).forEach { chunk ->
            val payload = JSONObject().apply {
                put("id_column", idColumn)
                put("ids", JSONArray(chunk))
            }
            val req = buildRequestBuilder(
                url = "$cleanUrl/api/sync/$table/delete",
                authToken = authToken,
                clientKey = clientKey
            ).post(payload.toString().toRequestBody(jsonMediaType)).build()
            execute(req)
        }
    }

    suspend fun deleteAllRows(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        table: String
    ) {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/sync/$table",
            authToken = authToken,
            clientKey = clientKey
        ).delete().build()
        execute(req)
    }

    suspend fun adjustProductStock(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        productId: String,
        delta: Int
    ) {
        if (delta == 0 || productId.isBlank()) return
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val payload = JSONObject().apply {
            put("product_id", productId)
            put("delta", delta)
        }
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/sync/products/adjust-stock",
            authToken = authToken,
            clientKey = clientKey
        ).post(payload.toString().toRequestBody(jsonMediaType)).build()
        execute(req)
    }

    suspend fun uploadImage(
        baseUrl: String,
        authToken: String,
        clientKey: String,
        fileName: String,
        jpegBytes: ByteArray
    ): String {
        val cleanUrl = normalizeBaseUrl(baseUrl)
        val multipartBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("folder", STORAGE_BUCKET_IMAGES)
            .addFormDataPart(
                "file",
                fileName,
                jpegBytes.toRequestBody(jpegMediaType)
            )
            .build()
        val req = buildRequestBuilder(
            url = "$cleanUrl/api/storage/upload",
            authToken = authToken,
            clientKey = clientKey
        ).post(multipartBody).build()
        val raw = execute(req)
        val obj = JSONObject(raw)
        val url = obj.optString("url")
            .ifBlank { obj.optJSONObject("data")?.optString("url").orEmpty() }
        if (url.isBlank()) {
            throw IOException("Server tidak mengembalikan URL gambar.")
        }
        return if (url.startsWith("http")) url else "$cleanUrl/${url.trimStart('/')}"
    }
}
