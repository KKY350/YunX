package com.yunx.app.ui.license

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.yunx.app.data.license.LicenseRepository
import com.yunx.app.data.license.LicenseResult

/**
 * 启动激活门：本地授权有效时才渲染主界面；否则显示卡密激活页。
 * 启动后会在后台联网校验一次，服务端明确拒绝时清除本地授权并回到激活页。
 */
@Composable
fun LicenseGate(
    repository: LicenseRepository,
    content: @Composable () -> Unit
) {
    var startupMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val current = repository.state
        if (current != null && current.isLocallyUsable()) {
            when (val result = repository.verify()) {
                is LicenseResult.Invalid -> startupMessage = result.message
                is LicenseResult.NetworkError -> Unit
                is LicenseResult.Success -> Unit
            }
        }
    }

    val state = repository.state
    if (state != null && state.isLocallyUsable()) {
        content()
    } else {
        ActivationScreen(
            repository = repository,
            initialMessage = startupMessage
        )
    }
}
