package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.PhoneNormalizer
import com.example.domain.model.UserAccount
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.OnDangerRedContainer
import com.example.ui.theme.OnSuccessGreenContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.KasirViewModel
import kotlinx.coroutines.delay

@Composable
fun LoginScreen(
    viewModel: KasirViewModel,
    onLoginSuccess: (UserAccount) -> Unit
) {
    var selectedRole by remember { mutableStateOf("Admin") } // "Admin" or "Kasir"
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var cashierToken by remember { mutableStateOf("") }

    var showRegisterDialog by remember { mutableStateOf(false) }
    var showServerConfigDialog by remember { mutableStateOf(false) }
    var showInlineServerPanel by remember { mutableStateOf(false) }
    var pendingVerifyEmail by remember { mutableStateOf<String?>(null) }
    var loginBannerMessage by remember { mutableStateOf<String?>(null) }
    var loginBannerIsError by remember { mutableStateOf(false) }

    val savedBaseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val savedClientKey by viewModel.apiClientKey.collectAsStateWithLifecycle()
    var inlineServerUrl by remember(savedBaseUrl) { mutableStateOf(savedBaseUrl) }
    var inlineClientKey by remember(savedClientKey) { mutableStateOf(savedClientKey) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            if (!showRegisterDialog && !showServerConfigDialog && pendingVerifyEmail == null) {
                val lower = msg.lowercase()
                loginBannerIsError = "gagal" in lower || "salah" in lower || "tidak valid" in lower ||
                    "wajib" in lower || "error" in lower || "ditolak" in lower ||
                    "belum diverifikasi" in lower || "404" in lower || "html" in lower
                if ("x-client-key" in lower || "client key" in lower || "404" in lower || "html" in lower) {
                    showInlineServerPanel = true
                }
                loginBannerMessage = msg
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 440.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Logo
                Image(
                    painter = painterResource(id = R.drawable.logo_mahika_tech),
                    contentDescription = "Logo Mahika Tech",
                    modifier = Modifier
                        .size(120.dp)
                        .clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Fit
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Kasir KU",
                    style = MaterialTheme.typography.headlineMedium,
                    color = SlateTextPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Sistem Kasir Pintar & Profesional",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))

                if (!loginBannerMessage.isNullOrBlank()) {
                    Surface(
                        color = if (loginBannerIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (loginBannerIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("login_feedback_banner")
                    ) {
                        Text(
                            text = loginBannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (loginBannerIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Top Small Role Switcher (Pill Buttons)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SlateBackground, RoundedCornerShape(10.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val isAdminSelected = selectedRole.equals("Admin", ignoreCase = true)
                            Button(
                                onClick = { selectedRole = "Admin" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("login_tab_admin"),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isAdminSelected) PrimaryBlue else PureWhite,
                                    contentColor = if (isAdminSelected) PureWhite else SlateTextSecondary
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Admin", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = { selectedRole = "Kasir" },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("login_tab_kasir"),
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (!isAdminSelected) PrimaryBlue else PureWhite,
                                    contentColor = if (!isAdminSelected) PureWhite else SlateTextSecondary
                                ),
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text("Kasir", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }

                        if (selectedRole.equals("Admin", ignoreCase = true)) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text("Email / Username Admin") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_username_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text("Kata Sandi") },
                                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.testTag("login_toggle_password")
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                                        )
                                    }
                                },
                                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        viewModel.login(
                                            username = username,
                                            password = password,
                                            onVerificationRequired = { email -> pendingVerifyEmail = email },
                                            onSuccess = onLoginSuccess
                                        )
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = {
                                    viewModel.login(
                                        username = username,
                                        password = password,
                                        onVerificationRequired = { email -> pendingVerifyEmail = email },
                                        onSuccess = onLoginSuccess
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("login_submit_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                            ) {
                                Text("Masuk", fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            OutlinedTextField(
                                value = cashierToken,
                                onValueChange = { cashierToken = it },
                                label = { Text("Masukkan Kode Token Kasir") },
                                leadingIcon = { Icon(Icons.Default.VpnKey, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Text,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { viewModel.loginByCashierToken(cashierToken, onLoginSuccess) }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_cashier_token_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Button(
                                onClick = { viewModel.loginByCashierToken(cashierToken, onLoginSuccess) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("login_cashier_submit_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                            ) {
                                Text("Masuk Kasir", fontWeight = FontWeight.SemiBold)
                            }
                        }

                        // Inline Pengaturan Server & Client Key inside Login Form
                        ServerClientKeyPanel(
                            viewModel = viewModel,
                            serverUrl = inlineServerUrl,
                            onServerUrlChange = { inlineServerUrl = it },
                            clientKey = inlineClientKey,
                            onClientKeyChange = { inlineClientKey = it },
                            expanded = showInlineServerPanel,
                            onExpandedChange = { showInlineServerPanel = it },
                            tagPrefix = "login"
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))

                // Bottom Small Register Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Belum punya akun Admin?", style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                    Spacer(Modifier.width(4.dp))
                    TextButton(
                        onClick = {
                            loginBannerMessage = null
                            showRegisterDialog = true
                        },
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("login_register_button"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text("Daftar", style = MaterialTheme.typography.bodyMedium, color = PrimaryBlue, fontWeight = FontWeight.Bold)
                    }
                }

                TextButton(
                    onClick = { showServerConfigDialog = true },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("login_server_config_button"),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = SlateTextSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Pengaturan Server & Client Key",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }

    if (showRegisterDialog) {
        AdminRegistrationDialog(
            viewModel = viewModel,
            onDismiss = { showRegisterDialog = false },
            onRegistered = { acc ->
                showRegisterDialog = false
                onLoginSuccess(acc)
            }
        )
    }

    pendingVerifyEmail?.let { unverifiedEmail ->
        OtpVerificationDialog(
            viewModel = viewModel,
            email = unverifiedEmail,
            onDismiss = { pendingVerifyEmail = null },
            onVerified = { acc ->
                pendingVerifyEmail = null
                onLoginSuccess(acc)
            }
        )
    }

    if (showServerConfigDialog) {
        LoginServerConfigDialog(
            viewModel = viewModel,
            initialBaseUrl = savedBaseUrl,
            initialClientKey = savedClientKey,
            onDismiss = { showServerConfigDialog = false },
            onSave = { url, key ->
                viewModel.saveHostingServerSettings(url, key) {
                    showServerConfigDialog = false
                    loginBannerIsError = false
                    loginBannerMessage = "Pengaturan Server & Client Key disimpan."
                }
            }
        )
    }
}

@Composable
private fun ServerClientKeyPanel(
    viewModel: KasirViewModel,
    serverUrl: String,
    onServerUrlChange: (String) -> Unit,
    clientKey: String,
    onClientKeyChange: (String) -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    tagPrefix: String
) {
    var isTesting by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var testIsError by remember { mutableStateOf(false) }

    Surface(
        color = SlateBackground,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clickable { onExpandedChange(!expanded) }
                    .testTag("${tagPrefix}_server_config_toggle"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Pengaturan Server & Client Key",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Tutup pengaturan server" else "Buka pengaturan server",
                    tint = SlateTextSecondary
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = {
                        onServerUrlChange(it)
                        testMessage = null
                    },
                    label = { Text("URL Server Hosting") },
                    placeholder = { Text("https://mahika.mitraweb.it/kasirku") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_server_url_input")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = clientKey,
                    onValueChange = {
                        onClientKeyChange(it)
                        testMessage = null
                    },
                    label = { Text("X-Client-Key (Opsional)") },
                    placeholder = { Text("Samakan dengan api_client_key di api/config.php") },
                    supportingText = {
                        Text("Disimpan permanen di perangkat & dikirim di header X-Client-Key.")
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${tagPrefix}_client_key_input")
                )
                if (!testMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = if (testIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (testIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${tagPrefix}_server_test_result")
                    ) {
                        Text(
                            text = testMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isTesting) return@OutlinedButton
                            isTesting = true
                            testMessage = null
                            viewModel.testServerConnectionInline(
                                serverUrl = serverUrl,
                                clientKey = clientKey,
                                onSuccess = { latency, normalized ->
                                    isTesting = false
                                    onServerUrlChange(normalized)
                                    testIsError = false
                                    testMessage = "Terhubung ke $normalized (${latency}ms) • X-Client-Key valid."
                                },
                                onError = { err ->
                                    isTesting = false
                                    testIsError = true
                                    testMessage = err
                                }
                            )
                        },
                        enabled = !isTesting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("${tagPrefix}_test_connection_button"),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (isTesting) "Menguji..." else "Tes Koneksi")
                    }
                    Button(
                        onClick = {
                            viewModel.saveHostingServerSettings(serverUrl, clientKey) {
                                testIsError = false
                                testMessage = "Pengaturan URL Server & X-Client-Key tersimpan permanen."
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${tagPrefix}_save_server_config_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Text("Simpan")
                    }
                }
            }
        }
    }
}

@Composable
private fun LoginServerConfigDialog(
    viewModel: KasirViewModel,
    initialBaseUrl: String,
    initialClientKey: String,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var serverUrl by remember(initialBaseUrl) { mutableStateOf(initialBaseUrl) }
    var clientKey by remember(initialClientKey) { mutableStateOf(initialClientKey) }
    var isTesting by remember { mutableStateOf(false) }
    var testMessage by remember { mutableStateOf<String?>(null) }
    var testIsError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan Server & Client Key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Samakan nilai X-Client-Key dengan 'api_client_key' di api/config.php hosting (kosongkan jika server tidak memakai client key).",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                OutlinedTextField(
                    value = serverUrl,
                    onValueChange = {
                        serverUrl = it
                        testMessage = null
                    },
                    label = { Text("URL Server Hosting") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_server_url_input")
                )
                OutlinedTextField(
                    value = clientKey,
                    onValueChange = {
                        clientKey = it
                        testMessage = null
                    },
                    label = { Text("X-Client-Key (Opsional)") },
                    placeholder = { Text("Kosongkan jika bebas") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dialog_client_key_input")
                )
                if (!testMessage.isNullOrBlank()) {
                    Surface(
                        color = if (testIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (testIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = testMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (testIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (isTesting) return@OutlinedButton
                        isTesting = true
                        testMessage = null
                        viewModel.testServerConnectionInline(
                            serverUrl = serverUrl,
                            clientKey = clientKey,
                            onSuccess = { latency, normalized ->
                                isTesting = false
                                serverUrl = normalized
                                testIsError = false
                                testMessage = "Terhubung ke $normalized (${latency}ms) • X-Client-Key valid."
                            },
                            onError = { err ->
                                isTesting = false
                                testIsError = true
                                testMessage = err
                            }
                        )
                    },
                    enabled = !isTesting,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_test_connection_button")
                ) {
                    Text(if (isTesting) "Menguji Koneksi..." else "Tes Koneksi")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(serverUrl, clientKey) },
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("login_server_config_save_button"),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun OtpVerificationDialog(
    viewModel: KasirViewModel,
    email: String,
    onDismiss: () -> Unit,
    onVerified: (UserAccount) -> Unit
) {
    var otpCode by remember { mutableStateOf("") }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var bannerMessage by remember { mutableStateOf<String?>("Masukkan 6 digit kode OTP yang dikirim ke email $email.") }
    var bannerIsError by remember { mutableStateOf(false) }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000L)
            resendSeconds -= 1
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Verifikasi Email OTP (6 Digit)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!bannerMessage.isNullOrBlank()) {
                    Surface(
                        color = if (bannerIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (bannerIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("login_otp_banner")
                    ) {
                        Text(
                            text = bannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (bannerIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = { raw ->
                        otpCode = raw.filter(Char::isDigit).take(6)
                    },
                    label = { Text("Kode OTP 6 Digit *") },
                    placeholder = { Text("123456") },
                    supportingText = { Text("${otpCode.length}/6 digit angka (berlaku 10 menit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("login_verify_otp_input")
                )
                TextButton(
                    onClick = {
                        viewModel.resendEmailRegistrationOtp(
                            email = email,
                            onSent = { msg ->
                                resendSeconds = 60
                                bannerIsError = false
                                bannerMessage = msg
                            },
                            onError = { err ->
                                bannerIsError = true
                                bannerMessage = err
                            }
                        )
                    },
                    enabled = resendSeconds == 0,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("login_resend_otp_button")
                ) {
                    Text(
                        text = if (resendSeconds > 0) "Kirim Ulang OTP (${resendSeconds}d)" else "Kirim Ulang OTP",
                        color = if (resendSeconds > 0) SlateTextMuted else PrimaryBlue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.verifyEmailRegistrationOtp(
                        email = email,
                        otpCode = otpCode,
                        onSuccess = onVerified,
                        onError = { err ->
                            bannerIsError = true
                            bannerMessage = err
                        }
                    )
                },
                enabled = otpCode.length == 6,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("login_verify_otp_submit"),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
            ) {
                Text("Verifikasi & Masuk")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}

@Composable
private fun AdminRegistrationDialog(
    viewModel: KasirViewModel,
    onDismiss: () -> Unit,
    onRegistered: (UserAccount) -> Unit
) {
    val savedBaseUrl by viewModel.apiBaseUrl.collectAsStateWithLifecycle()
    val savedClientKey by viewModel.apiClientKey.collectAsStateWithLifecycle()

    var email by remember { mutableStateOf("") }
    var storeName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var otpCode by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(false) }
    var resendSeconds by remember { mutableIntStateOf(0) }
    var serverUrl by remember(savedBaseUrl) { mutableStateOf(savedBaseUrl) }
    var clientKey by remember(savedClientKey) { mutableStateOf(savedClientKey) }
    var showServerConfig by remember { mutableStateOf(false) }
    var dialogBannerMessage by remember { mutableStateOf<String?>(null) }
    var dialogBannerIsError by remember { mutableStateOf(false) }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000L)
            resendSeconds -= 1
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            val lower = msg.lowercase()
            dialogBannerIsError = "gagal" in lower || "tidak valid" in lower || "wajib" in lower ||
                "minimal" in lower || "salah" in lower || "tidak ada koneksi" in lower ||
                "sudah terdaftar" in lower || "kedaluwarsa" in lower || "error" in lower ||
                "404" in lower || "html" in lower
            if ("x-client-key" in lower || "client key" in lower || "404" in lower || "html" in lower) {
                showServerConfig = true
            }
            dialogBannerMessage = msg
        }
    }

    val normalizedPhone628 = remember(phone) { PhoneNormalizer.normalize628(phone) }
    val normalizedPhone08 = remember(phone) { PhoneNormalizer.normalize08OrNull(phone).orEmpty() }
    val isPhoneValid = normalizedPhone628.isNotBlank() && normalizedPhone08.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (codeSent) "Verifikasi Kode OTP Email" else "Pendaftaran Akun Admin Baru"
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!dialogBannerMessage.isNullOrBlank()) {
                    Surface(
                        color = if (dialogBannerIsError) DangerRedContainer else SuccessGreenContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (dialogBannerIsError) DangerRed.copy(alpha = 0.5f) else SuccessGreen.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("reg_feedback_banner")
                    ) {
                        Text(
                            text = dialogBannerMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (dialogBannerIsError) OnDangerRedContainer else OnSuccessGreenContainer,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                if (!codeSent) {
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text("Nama Toko / Usaha *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_store_name")
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Admin *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth().testTag("reg_email")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { raw ->
                            phone = raw.filter { ch -> ch.isDigit() || ch == '+' }
                        },
                        label = { Text("Nomor HP / WhatsApp *") },
                        placeholder = { Text("081234567890 atau +6281234567890") },
                        isError = phone.isNotBlank() && !isPhoneValid,
                        supportingText = {
                            Text(
                                text = if (phone.isNotBlank() && !isPhoneValid) {
                                    "Format tidak valid. Gunakan 08... atau +628... (10–14 digit)."
                                } else if (isPhoneValid) {
                                    "Tervalidasi: +$normalizedPhone628 ($normalizedPhone08)"
                                } else {
                                    "Wajib diisi untuk sinkronisasi akun & Pusat Coin server."
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth().testTag("reg_phone")
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Kata Sandi *") },
                        supportingText = {
                            Text("Minimal 6 karakter.")
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (passwordVisible) "Sembunyikan kata sandi" else "Tampilkan kata sandi"
                                )
                            }
                        },
                        singleLine = true,
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth().testTag("reg_password")
                    )

                    ServerClientKeyPanel(
                        viewModel = viewModel,
                        serverUrl = serverUrl,
                        onServerUrlChange = { serverUrl = it },
                        clientKey = clientKey,
                        onClientKeyChange = { clientKey = it },
                        expanded = showServerConfig,
                        onExpandedChange = { showServerConfig = it },
                        tagPrefix = "reg"
                    )

                    Button(
                        onClick = {
                            dialogBannerMessage = null
                            viewModel.registerAndSendEmailOtp(
                                email = email,
                                storeName = storeName,
                                phone = phone,
                                password = password,
                                serverUrl = serverUrl,
                                clientKey = clientKey,
                                onOtpSent = { _, msg ->
                                    codeSent = true
                                    otpCode = ""
                                    resendSeconds = 60
                                    dialogBannerIsError = false
                                    dialogBannerMessage = msg
                                },
                                onAutoVerified = onRegistered,
                                onError = { err ->
                                    dialogBannerIsError = true
                                    dialogBannerMessage = err
                                    if ("x-client-key" in err.lowercase() || "client key" in err.lowercase() || "404" in err.lowercase()) {
                                        showServerConfig = true
                                    }
                                }
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reg_send_code_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Text("Daftar & Kirim OTP Email", fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Text(
                        text = "Kode verifikasi 6 digit telah dikirim ke email ${email.trim()}. Masukkan kode di bawah sebelum 10 menit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { raw ->
                            otpCode = raw.filter(Char::isDigit).take(6)
                        },
                        label = { Text("Kode OTP Email (6 Digit) *") },
                        placeholder = { Text("123456") },
                        supportingText = {
                            Text("${otpCode.length}/6 digit angka (berlaku 10 menit)")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_otp_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                dialogBannerMessage = null
                                viewModel.resendEmailRegistrationOtp(
                                    email = email,
                                    phone = phone,
                                    serverUrl = serverUrl,
                                    clientKey = clientKey,
                                    onSent = { msg ->
                                        resendSeconds = 60
                                        dialogBannerIsError = false
                                        dialogBannerMessage = msg
                                    },
                                    onError = { err ->
                                        dialogBannerIsError = true
                                        dialogBannerMessage = err
                                        if ("x-client-key" in err.lowercase() || "client key" in err.lowercase()) {
                                            showServerConfig = true
                                        }
                                    }
                                )
                            },
                            enabled = resendSeconds == 0,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reg_resend_otp_button")
                        ) {
                            Text(
                                text = if (resendSeconds > 0) "Kirim Ulang OTP (${resendSeconds}d)" else "Kirim Ulang OTP",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (resendSeconds > 0) SlateTextMuted else PrimaryBlue,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        TextButton(
                            onClick = {
                                codeSent = false
                                otpCode = ""
                                dialogBannerMessage = null
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reg_edit_data_button")
                        ) {
                            Text("Ubah Email", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (codeSent) {
                Button(
                    onClick = {
                        dialogBannerMessage = null
                        viewModel.verifyEmailRegistrationOtp(
                            email = email,
                            otpCode = otpCode,
                            storeName = storeName,
                            phone = phone,
                            password = password,
                            serverUrl = serverUrl,
                            clientKey = clientKey,
                            onSuccess = onRegistered,
                            onError = { err ->
                                dialogBannerIsError = true
                                dialogBannerMessage = err
                                if ("x-client-key" in err.lowercase() || "client key" in err.lowercase()) {
                                    showServerConfig = true
                                }
                            }
                        )
                    },
                    enabled = otpCode.length == 6,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp).testTag("reg_verify_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Verifikasi OTP & Masuk")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Batal")
            }
        }
    )
}
