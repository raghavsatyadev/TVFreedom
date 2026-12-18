@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package io.github.raghavsatyadev.tvfreedom.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.raghavsatyadev.appkit.onboarding.OnboardingAnswers
import io.github.raghavsatyadev.appkit.onboarding.OnboardingTextField
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.tv.Candidate
import io.github.raghavsatyadev.tvfreedom.tv.TvLink

private const val STEP_ID = "connect_tv"
private const val FIELD_IP = "ip"
private const val FIELD_PORT = "port"
private const val FIELD_PAIR_IP = "pair_ip"
private const val FIELD_PAIR_PORT = "pair_port"
private const val FLAG_SHOW_PAIR = "connect_tv.show_pair"
private const val FLAG_SUBMITTED_IP = "connect_tv.submitted_ip"
private const val FLAG_SUBMITTED_PAIR = "connect_tv.submitted_pair"

/** Secret field descriptor so the 6-digit pairing code lives only in [OnboardingAnswers.secrets]. */
val OnboardingPairCodeField = OnboardingTextField(
    id = "pair_code",
    label = "6-digit pairing code",
    placeholder = "123456",
    secret = true,
    keyboardType = KeyboardType.NumberPassword,
    validate = { code -> if (code.length == 6 && code.all(Char::isDigit)) null else "Enter all 6 digits shown on the TV." },
)

/**
 * Interactive TV connection section inside onboarding:
 * live Wi-Fi discovery, saved TVs, manual IP + port entry with validation,
 * secret 6-digit Wireless debugging pairing, live connection progress, and retryable errors.
 */
@Composable
fun OnboardingConnectPanel(
    answers: OnboardingAnswers,
    onUpdateAnswers: ((OnboardingAnswers) -> OnboardingAnswers) -> Unit,
    modifier: Modifier = Modifier,
    localNetworkGranted: Boolean = true,
    onRequestLocalNetwork: () -> Unit = {},
    scanning: Boolean = false,
    stage: OnboardingConnectStage = OnboardingConnectStage.Idle,
    candidates: List<Candidate> = emptyList(),
    savedTvs: List<SavedTv> = emptyList(),
    keyFingerprint: String = "",
    connectedTvName: String? = null,
    connectedTvAddress: String? = null,
    connectedAndroidVersion: String? = null,
    onScanTvs: () -> Unit = {},
    onConnectManual: (host: String, port: String) -> Unit = { _, _ -> },
    onConnectSaved: (SavedTv) -> Unit = {},
    onPair: (host: String, port: String, code: String) -> Unit = { _, _, _ -> },
    onRetry: (host: String, port: String, pairHost: String, pairPort: String, pairCode: String) -> Unit = { _, _, _, _, _ -> },
    onDismissError: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val ipValue = answers.text("$STEP_ID.$FIELD_IP").orEmpty()
    val portValue = answers.text("$STEP_ID.$FIELD_PORT") ?: "5555"
    val pairIpValue = answers.text("$STEP_ID.$FIELD_PAIR_IP").orEmpty()
    val pairPortValue = answers.text("$STEP_ID.$FIELD_PAIR_PORT").orEmpty()
    val pairCodeValue = answers.fieldValue(STEP_ID, OnboardingPairCodeField)
    val showPair = answers.flag(FLAG_SHOW_PAIR, default = false) || stage is OnboardingConnectStage.NeedsPairing ||
        (stage is OnboardingConnectStage.Failed && stage.isPairing) || stage is OnboardingConnectStage.Pairing
    val connecting = stage is OnboardingConnectStage.CheckingReachability ||
        stage is OnboardingConnectStage.WaitingApproval ||
        stage is OnboardingConnectStage.Pairing ||
        stage is OnboardingConnectStage.FindingAfterPair ||
        stage is OnboardingConnectStage.ReadingInfo

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (connectedTvName != null) {
            ConnectedTvBanner(connectedTvName, connectedTvAddress, connectedAndroidVersion)
        }
        if (!localNetworkGranted && connectedTvName == null) {
            LocalWifiNeededCard(onRequestLocalNetwork)
        }
        if (stage !is OnboardingConnectStage.Idle && !(stage is OnboardingConnectStage.Connected && connectedTvName != null)) {
            LiveStageCard(
                stage = stage,
                keyFingerprint = keyFingerprint,
                onRetry = { onRetry(ipValue, portValue, pairIpValue, pairPortValue, pairCodeValue) },
                onDismissError = onDismissError,
            )
        }

        DiscoveredTvsSection(
            scanning = scanning,
            connecting = connecting,
            localNetworkGranted = localNetworkGranted,
            candidates = candidates,
            savedTvs = savedTvs,
            onScanTvs = onScanTvs,
            onConnectSaved = onConnectSaved,
            onSelectCandidate = { c ->
                val parsed = TvLink.parseAddress(c.address)
                val host = parsed?.first ?: c.address.substringBeforeLast(':')
                val port = (parsed?.second ?: 5555).toString()
                if (c.pairing) {
                    onUpdateAnswers { a ->
                        a.withText("$STEP_ID.$FIELD_PAIR_IP", host)
                            .withText("$STEP_ID.$FIELD_PAIR_PORT", port)
                            .withFlag(FLAG_SHOW_PAIR, true)
                    }
                } else {
                    onUpdateAnswers { a -> a.withText("$STEP_ID.$FIELD_IP", host).withText("$STEP_ID.$FIELD_PORT", port) }
                    onConnectManual(host, port)
                }
            },
        )

        ManualIpPortCard(
            ip = ipValue,
            port = portValue,
            submitted = answers.flag(FLAG_SUBMITTED_IP),
            connecting = connecting,
            onIpChange = { raw -> updateHostField(onUpdateAnswers, FIELD_IP, FIELD_PORT, raw) },
            onPortChange = { raw ->
                onUpdateAnswers { a -> a.withText("$STEP_ID.$FIELD_PORT", raw.filter(Char::isDigit).take(5)) }
            },
            onConnect = {
                onUpdateAnswers { a -> a.withFlag(FLAG_SUBMITTED_IP, true) }
                if (TvLink.validateHost(ipValue) == null && TvLink.validatePort(portValue) == null) {
                    onConnectManual(ipValue, portValue)
                }
            },
        )

        TextButton(
            onClick = { onUpdateAnswers { a -> a.withFlag(FLAG_SHOW_PAIR, !showPair) } },
            enabled = !connecting,
            shapes = ButtonDefaults.shapes(),
        ) {
            Icon(Icons.Link, null, Modifier.padding(end = 6.dp).size(18.dp))
            Text(if (showPair) "Hide pairing code entry" else "Pair with a 6-digit code (Android 11+)")
        }

        AnimatedVisibility(showPair) {
            PairingFormCard(
                pairIp = pairIpValue,
                pairPort = pairPortValue,
                pairCode = pairCodeValue,
                submitted = answers.flag(FLAG_SUBMITTED_PAIR),
                connecting = connecting,
                onPairIpChange = { raw -> updateHostField(onUpdateAnswers, FIELD_PAIR_IP, FIELD_PAIR_PORT, raw) },
                onPairPortChange = { raw ->
                    onUpdateAnswers { a -> a.withText("$STEP_ID.$FIELD_PAIR_PORT", raw.filter(Char::isDigit).take(5)) }
                },
                onPairCodeChange = { raw ->
                    onUpdateAnswers { a -> a.withFieldValue(STEP_ID, OnboardingPairCodeField, raw.filter(Char::isDigit).take(6)) }
                },
                onSubmitPair = {
                    onUpdateAnswers { a -> a.withFlag(FLAG_SUBMITTED_PAIR, true) }
                    if (TvLink.validateHost(pairIpValue) == null && TvLink.validatePort(pairPortValue) == null && pairCodeValue.length == 6) {
                        val codeSnapshot = pairCodeValue
                        onUpdateAnswers { a ->
                            a.copy(secrets = a.secrets - OnboardingAnswers.fieldKey(STEP_ID, OnboardingPairCodeField.id))
                        }
                        onPair(pairIpValue, pairPortValue, codeSnapshot)
                    }
                },
            )
        }

        if (connectedTvName == null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colors.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Connecting is optional. Without a TV, you can browse Settings and home layouts, while cleaning, app tools, remote control, and file transfer wait until a TV is connected.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

private fun updateHostField(
    onUpdateAnswers: ((OnboardingAnswers) -> OnboardingAnswers) -> Unit,
    ipField: String,
    portField: String,
    raw: String,
) {
    val split = splitHostPortIfPasted(raw)
    onUpdateAnswers { a ->
        if (split != null) {
            a.withText("$STEP_ID.$ipField", split.first).withText("$STEP_ID.$portField", split.second)
        } else {
            a.withText("$STEP_ID.$ipField", raw)
        }
    }
}

@Composable
private fun ManualIpPortCard(
    ip: String,
    port: String,
    submitted: Boolean,
    connecting: Boolean,
    onIpChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onConnect: () -> Unit,
) {
    val canConnect = !connecting && TvLink.validateHost(ip) == null && TvLink.validatePort(port) == null
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Or enter IP address and port", style = MaterialTheme.typography.titleSmall)
            HostPortRow(
                host = ip,
                port = port,
                hostLabel = "TV IP address",
                portLabel = "Port",
                portPlaceholder = "5555",
                portImeAction = ImeAction.Done,
                submitted = submitted,
                enabled = !connecting,
                onHostChange = onIpChange,
                onPortChange = onPortChange,
            )
            Button(onClick = onConnect, enabled = canConnect, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
                Text("Connect to TV")
            }
        }
    }
}

@Composable
private fun PairingFormCard(
    pairIp: String,
    pairPort: String,
    pairCode: String,
    submitted: Boolean,
    connecting: Boolean,
    onPairIpChange: (String) -> Unit,
    onPairPortChange: (String) -> Unit,
    onPairCodeChange: (String) -> Unit,
    onSubmitPair: () -> Unit,
) {
    var revealed by remember { mutableStateOf(false) }
    var codeLeft by remember { mutableStateOf(false) }
    var codeFocused by remember { mutableStateOf(false) }
    val codeError = if (submitted || (codeLeft && pairCode.isNotBlank())) OnboardingPairCodeField.validate(pairCode) else null
    val canPair = !connecting && TvLink.validateHost(pairIp) == null && TvLink.validatePort(pairPort) == null && pairCode.length == 6

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Wireless debugging pairing", style = MaterialTheme.typography.titleSmall)
            Text(
                text = "On the TV open Developer options > Wireless debugging > Pair device with pairing code.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HostPortRow(
                host = pairIp,
                port = pairPort,
                hostLabel = "Pairing IP",
                portLabel = "Pair port",
                portPlaceholder = "37841",
                portImeAction = ImeAction.Next,
                submitted = submitted,
                enabled = !connecting,
                onHostChange = onPairIpChange,
                onPortChange = onPairPortChange,
            )
            OutlinedTextField(
                value = pairCode,
                onValueChange = onPairCodeChange,
                modifier = Modifier.fillMaxWidth().onFocusChanged {
                    if (it.isFocused) codeFocused = true else if (codeFocused) codeLeft = true
                },
                singleLine = true,
                enabled = !connecting,
                label = { Text(OnboardingPairCodeField.label) },
                placeholder = { Text("123456") },
                isError = codeError != null,
                supportingText = codeError?.let { { Text(it) } },
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.NumberPassword,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { revealed = !revealed }, shapes = ButtonDefaults.shapes()) {
                        Text(if (revealed) "Hide" else "Show", maxLines = 1, softWrap = false)
                    }
                },
            )
            Button(onClick = onSubmitPair, enabled = canPair, shapes = ButtonDefaults.shapes(), modifier = Modifier.fillMaxWidth()) {
                Text("Pair and connect")
            }
        }
    }
}

@Composable
private fun HostPortRow(
    host: String,
    port: String,
    hostLabel: String,
    portLabel: String,
    portPlaceholder: String,
    portImeAction: ImeAction,
    submitted: Boolean,
    enabled: Boolean,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
) {
    var hostLeft by remember { mutableStateOf(false) }
    var hostFocused by remember { mutableStateOf(false) }
    var portLeft by remember { mutableStateOf(false) }
    var portFocused by remember { mutableStateOf(false) }

    val hostError = if (submitted || (hostLeft && host.isNotBlank())) TvLink.validateHost(host) else null
    val portError = if (submitted || (portLeft && port.isNotBlank())) TvLink.validatePort(port) else null

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = host,
            onValueChange = onHostChange,
            modifier = Modifier.weight(1f).onFocusChanged {
                if (it.isFocused) hostFocused = true else if (hostFocused) hostLeft = true
            },
            singleLine = true,
            enabled = enabled,
            label = { Text(hostLabel) },
            placeholder = { Text("192.168.1.20") },
            isError = hostError != null,
            supportingText = hostError?.let { { Text(it) } },
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next),
        )
        OutlinedTextField(
            value = port,
            onValueChange = onPortChange,
            modifier = Modifier.width(104.dp).onFocusChanged {
                if (it.isFocused) portFocused = true else if (portFocused) portLeft = true
            },
            singleLine = true,
            enabled = enabled,
            label = { Text(portLabel) },
            placeholder = { Text(portPlaceholder) },
            isError = portError != null,
            supportingText = portError?.let { { Text(it) } },
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = portImeAction),
        )
    }
}

private fun splitHostPortIfPasted(raw: String): Pair<String, String>? {
    val trimmed = raw.trim()
    val colon = trimmed.indexOf(':')
    if (colon <= 0 || colon != trimmed.lastIndexOf(':')) return null
    val host = trimmed.substring(0, colon)
    val port = trimmed.substring(colon + 1).filter(Char::isDigit).take(5)
    return if (port.isNotEmpty()) host to port else null
}

@Preview(name = "Onboarding connect dark", showBackground = true)
@Composable
private fun OnboardingConnectPanelDarkPreview() {
    TvFreedomTheme(darkTheme = true) {
        OnboardingConnectPanel(
            answers = OnboardingAnswers(),
            onUpdateAnswers = {},
            modifier = Modifier.padding(16.dp),
            stage = OnboardingConnectStage.WaitingApproval("192.168.1.108:5555"),
            keyFingerprint = "A1:B2:C3:D4",
            candidates = listOf(Candidate(address = "192.168.1.108:5555", why = "mDNS", hostname = "MiTV-MOOR0")),
        )
    }
}

@Preview(name = "Onboarding connect light", showBackground = true)
@Composable
private fun OnboardingConnectPanelLightPreview() {
    TvFreedomTheme(darkTheme = false) {
        OnboardingConnectPanel(
            answers = OnboardingAnswers(),
            onUpdateAnswers = {},
            modifier = Modifier.padding(16.dp),
            connectedTvName = "Living Room TV",
            connectedTvAddress = "192.168.1.108:5555",
            connectedAndroidVersion = "11",
        )
    }
}
