package app.tuloka.presentation.proxy.components

import androidx.compose.runtime.Composable
import app.tuloka.core.telegram.TelegramProxyType
import app.tuloka.resources.Res
import app.tuloka.resources.proxy_type_http
import app.tuloka.resources.proxy_type_mtproto
import app.tuloka.resources.proxy_type_socks5
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun typeLabel(type: TelegramProxyType): String = stringResource(
    when (type) {
        TelegramProxyType.SOCKS5 -> Res.string.proxy_type_socks5
        TelegramProxyType.MTPROTO -> Res.string.proxy_type_mtproto
        TelegramProxyType.HTTP -> Res.string.proxy_type_http
    }
)
