package com.recallingmemories.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.recallingmemories.service.PasswordVerifyResult
import com.recallingmemories.ui.component.recappBackground
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 应用锁锁屏：优先自动拉起生物识别，同时始终保留应用密码输入。
 * 密码长度正确时自动提交（少点一次），也可点击「解锁」按钮。
 */
@Composable
fun AppLockScreen(
    passwordLength: Int,
    biometricEnabled: Boolean,
    lockoutRemainingMs: () -> Long,
    onBiometricUnlock: ((Boolean) -> Unit) -> Unit,
    verifyPassword: suspend (String) -> PasswordVerifyResult,
    onUnlockSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var verifying by remember { mutableStateOf(false) }
    var lockoutRemaining by remember { mutableStateOf(lockoutRemainingMs()) }
    var autoPrompted by remember { mutableStateOf(false) }
    var biometricPromptActive by remember { mutableStateOf(false) }

    LaunchedEffect(lockoutRemaining) {
        if (lockoutRemaining > 0) {
            delay(250)
            lockoutRemaining = lockoutRemainingMs()
        }
    }

    fun launchBiometric() {
        if (!biometricEnabled || biometricPromptActive || verifying || lockoutRemaining > 0) return
        biometricPromptActive = true
        onBiometricUnlock { success ->
            biometricPromptActive = false
            if (success) {
                onUnlockSuccess()
            }
        }
    }

    fun submitPassword() {
        if (verifying || lockoutRemaining > 0 || password.length != passwordLength) return
        val candidate = password
        verifying = true
        errorMessage = null
        scope.launch {
            when (val result = verifyPassword(candidate)) {
                PasswordVerifyResult.Success -> {
                    verifying = false
                    password = ""
                    onUnlockSuccess()
                }
                is PasswordVerifyResult.Wrong -> {
                    verifying = false
                    password = ""
                    errorMessage = "密码错误，还可尝试 ${result.remainingAttempts} 次"
                }
                is PasswordVerifyResult.LockedOut -> {
                    verifying = false
                    password = ""
                    errorMessage = null
                    lockoutRemaining = result.remainingMs
                }
                PasswordVerifyResult.Disabled -> {
                    verifying = false
                    onUnlockSuccess()
                }
            }
        }
    }

    // 输入达到设定长度后自动校验，减少一次点击；错误后清空输入避免重复触发。
    LaunchedEffect(password, passwordLength, lockoutRemaining) {
        if (password.length == passwordLength && lockoutRemaining <= 0 && !verifying) {
            submitPassword()
        }
    }

    // 进入锁屏后自动拉起一次生物识别；用户取消后仍可点击按钮重试或输入密码。
    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && !autoPrompted && lockoutRemainingMs() <= 0) {
            delay(300)
            if (lockoutRemainingMs() <= 0) {
                autoPrompted = true
                launchBiometric()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .recappBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                contentColor = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier
                            .padding(22.dp)
                            .size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "拾忆已锁定",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "验证身份后继续查看你的记忆",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (biometricEnabled) {
                Button(
                    onClick = { launchBiometric() },
                    enabled = lockoutRemaining <= 0 && !verifying && !biometricPromptActive,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "使用指纹 / 面容解锁",
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "或使用应用密码",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            OutlinedTextField(
                value = password,
                onValueChange = { value ->
                    val digits = value.filter { it in '0'..'9' }.take(passwordLength)
                    password = digits
                    errorMessage = null
                },
                label = { Text("应用密码（${passwordLength} 位数字）") },
                singleLine = true,
                enabled = !verifying && lockoutRemaining <= 0,
                isError = errorMessage != null,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submitPassword() }),
                textStyle = MaterialTheme.typography.titleLarge.copy(textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            val lockoutText = if (lockoutRemaining > 0) {
                val seconds = ((lockoutRemaining + 999) / 1000).coerceAtLeast(1)
                "尝试次数过多，请 $seconds 秒后再试"
            } else {
                null
            }
            val hintText = errorMessage ?: lockoutText
            if (hintText != null) {
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "忘记密码只能通过清除应用数据重置",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedButton(
                onClick = { submitPassword() },
                enabled = password.length == passwordLength && lockoutRemaining <= 0 && !verifying,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(if (verifying) "验证中…" else "解锁")
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "所有数据仅保存在本机",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }
    }
}