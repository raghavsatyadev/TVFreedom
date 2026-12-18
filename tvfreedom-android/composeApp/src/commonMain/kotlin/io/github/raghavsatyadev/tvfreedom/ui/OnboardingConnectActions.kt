package io.github.raghavsatyadev.tvfreedom.ui

import androidx.lifecycle.viewModelScope
import io.github.raghavsatyadev.tvfreedom.store.SavedTv
import io.github.raghavsatyadev.tvfreedom.tv.ConnectResult
import io.github.raghavsatyadev.tvfreedom.tv.TvLink
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Live discovery for onboarding Step 3 without locking global busy state. */
fun TvFreedomViewModel.startOnboardingScan(userTriggered: Boolean = false) {
    if (onboardingScanJob?.isActive == true) return
    if (link.localIp() == null) {
        update {
            copy(
                candidates = emptyList(),
                searched = true,
                onboardingScanning = false,
                onboardingConnectStage = if (userTriggered) {
                    OnboardingConnectStage.Failed(
                        address = "",
                        message = "This phone is not on Wi-Fi. Join the TV's Wi-Fi, or enter its IP and port below.",
                    )
                } else {
                    onboardingConnectStage
                },
            )
        }
        return
    }
    update { copy(onboardingScanning = true) }
    onboardingScanJob = viewModelScope.launch {
        try {
            val found = withContext(Dispatchers.IO) { link.find() }
            if (state.screen == Screen.SETUP) {
                update { copy(candidates = found, searched = true, onboardingScanning = false) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            update { copy(onboardingScanning = false) }
        } finally {
            if (state.onboardingScanning) update { copy(onboardingScanning = false) }
        }
    }
}

fun TvFreedomViewModel.cancelOnboardingWork() {
    onboardingScanJob?.cancel()
    onboardingConnectJob?.cancel()
    update { copy(onboardingScanning = false, onboardingConnectStage = OnboardingConnectStage.Idle) }
}

fun TvFreedomViewModel.resetOnboardingConnectError() {
    update { copy(onboardingConnectStage = OnboardingConnectStage.Idle) }
}

/** Connect to a TV inside onboarding Step 3 with live reachability, TV approval, and clear retryable errors. */
fun TvFreedomViewModel.connectFromOnboarding(hostText: String, portText: String) {
    val cleanHost = hostText.trim()
    val cleanPort = portText.trim().ifEmpty { "5555" }
    val hostErr = TvLink.validateHost(cleanHost)
    if (hostErr != null) {
        update { copy(onboardingConnectStage = OnboardingConnectStage.Failed(cleanHost, hostErr)) }
        return
    }
    val portErr = TvLink.validatePort(cleanPort)
    if (portErr != null) {
        update { copy(onboardingConnectStage = OnboardingConnectStage.Failed("$cleanHost:$cleanPort", portErr)) }
        return
    }
    val port = cleanPort.toInt()
    typedAddress = "$cleanHost:$port"
    onboardingScanJob?.cancel()
    onboardingConnectJob?.cancel()
    onboardingConnectJob = viewModelScope.launch {
        connectAddressInOnboarding(cleanHost, port)
    }
}

fun TvFreedomViewModel.connectSavedFromOnboarding(saved: SavedTv) {
    typedAddress = saved.address
    onboardingScanJob?.cancel()
    onboardingConnectJob?.cancel()
    onboardingConnectJob = viewModelScope.launch {
        val addr = saved.address
        update { copy(onboardingScanning = false, onboardingConnectStage = OnboardingConnectStage.CheckingReachability(addr)) }
        val reachable = withContext(Dispatchers.IO) { link.isReachable(saved.host, saved.port, 2500) }
        if (reachable) {
            connectAddressInOnboarding(saved.host, saved.port, skipReachabilityCheck = true)
            return@launch
        }
        if (saved.serial.isNotEmpty() && link.localIp() != null) {
            update { copy(onboardingConnectStage = OnboardingConnectStage.FindingAfterPair(saved.host)) }
            val relocated = relocateBySerial(saved.serial, wide = saved.port == 5555)
            if (relocated != null) {
                update { copy(onboardingConnectStage = OnboardingConnectStage.ReadingInfo(relocated.address)) }
                val info = finishConnect(relocated)
                if (info != null) {
                    update {
                        copy(
                            onboardingConnectStage = OnboardingConnectStage.Connected(
                                name = "${info.brand} ${info.model}".trim(),
                                address = relocated.address,
                                android = info.android,
                            )
                        )
                    }
                    return@launch
                }
            }
        }
        update {
            copy(
                onboardingConnectStage = OnboardingConnectStage.Failed(
                    address = addr,
                    message = "Could not reach ${saved.displayName} at $addr. Check that it is on the same Wi-Fi with debugging on.",
                )
            )
        }
    }
}

/** Pair with a 6-digit Wireless debugging code in onboarding Step 3, then locate and connect to the TV. */
fun TvFreedomViewModel.pairFromOnboarding(hostText: String, portText: String, code: String) {
    val cleanHost = hostText.trim()
    val cleanPort = portText.trim()
    val cleanCode = code.trim()
    val hostErr = TvLink.validateHost(cleanHost)
    if (hostErr != null) {
        update { copy(onboardingConnectStage = OnboardingConnectStage.Failed(cleanHost, hostErr, isPairing = true)) }
        return
    }
    val portErr = TvLink.validatePort(cleanPort)
    if (portErr != null) {
        update { copy(onboardingConnectStage = OnboardingConnectStage.Failed("$cleanHost:$cleanPort", portErr, isPairing = true)) }
        return
    }
    if (cleanCode.length != 6 || !cleanCode.all(Char::isDigit)) {
        update {
            copy(
                onboardingConnectStage = OnboardingConnectStage.Failed(
                    address = "$cleanHost:$cleanPort",
                    message = "Enter the 6-digit pairing code shown on your TV.",
                    isPairing = true,
                )
            )
        }
        return
    }
    val port = cleanPort.toInt()
    val address = "$cleanHost:$port"
    onboardingScanJob?.cancel()
    onboardingConnectJob?.cancel()
    onboardingConnectJob = viewModelScope.launch {
        update {
            copy(
                onboardingScanning = false,
                pairAddress = address,
                onboardingConnectStage = OnboardingConnectStage.Pairing(address),
            )
        }
        val result = try {
            link.pair(cleanHost, port, cleanCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "pairing failed: ${e.message ?: "unknown error"}"
        }
        if (result != "paired") {
            update {
                copy(
                    onboardingConnectStage = OnboardingConnectStage.Failed(
                        address = address,
                        message = "Pairing failed. Check the pairing IP, port, and 6-digit code on your TV.",
                        isPairing = true,
                    )
                )
            }
            return@launch
        }
        update { copy(showPair = false, onboardingConnectStage = OnboardingConnectStage.FindingAfterPair(cleanHost)) }
        val found = runCatching { withContext(Dispatchers.IO) { link.find() } }.getOrDefault(emptyList())
        update { copy(candidates = found, searched = true) }
        val same = found.firstOrNull { !it.pairing && it.address.substringBeforeLast(':') == cleanHost }
        val parsed = same?.let { TvLink.parseAddress(it.address) }
        if (parsed != null) {
            connectAddressInOnboarding(parsed.first, parsed.second, skipReachabilityCheck = true)
        } else {
            update {
                copy(
                    onboardingConnectStage = OnboardingConnectStage.Failed(
                        address = cleanHost,
                        message = "Paired with $cleanHost. Now enter the main Wireless debugging IP and port shown on your TV.",
                    )
                )
            }
        }
    }
}

private suspend fun TvFreedomViewModel.connectAddressInOnboarding(
    host: String,
    port: Int,
    skipReachabilityCheck: Boolean = false,
) {
    val address = "$host:$port"
    try {
        if (!skipReachabilityCheck) {
            update {
                copy(
                    onboardingScanning = false,
                    onboardingConnectStage = OnboardingConnectStage.CheckingReachability(address),
                )
            }
            val reachable = withContext(Dispatchers.IO) { link.isReachable(host, port, 3000) }
            if (!reachable) {
                update {
                    copy(
                        onboardingConnectStage = OnboardingConnectStage.Failed(
                            address = address,
                            message = "Could not reach $address. Check that the TV is on, on the same Wi-Fi, and debugging is turned on.",
                        )
                    )
                }
                return
            }
        }
        update { copy(onboardingConnectStage = OnboardingConnectStage.WaitingApproval(address)) }
        val t = link.tv(host, port)
        when (val r = t.connect()) {
            ConnectResult.Ok -> {
                update { copy(onboardingConnectStage = OnboardingConnectStage.ReadingInfo(address)) }
                val info = finishConnect(t)
                if (info == null) {
                    update {
                        copy(
                            onboardingConnectStage = OnboardingConnectStage.Failed(
                                address = address,
                                message = "$address answered, but it does not look like an Android TV.",
                            )
                        )
                    }
                } else {
                    update {
                        copy(
                            onboardingConnectStage = OnboardingConnectStage.Connected(
                                name = "${info.brand} ${info.model}".trim(),
                                address = t.address,
                                android = info.android,
                            )
                        )
                    }
                }
            }
            ConnectResult.PairingRequired -> {
                update {
                    copy(
                        showPair = true,
                        pairAddress = host,
                        onboardingConnectStage = OnboardingConnectStage.NeedsPairing(
                            address = host,
                            message = "This TV uses Wireless debugging and needs a 6-digit pairing code first.",
                        ),
                    )
                }
            }
            is ConnectResult.Failed -> {
                update {
                    copy(
                        onboardingConnectStage = OnboardingConnectStage.Failed(
                            address = address,
                            message = "Could not connect to $address. Check that debugging is enabled and approve the prompt on your TV.",
                        )
                    )
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        update {
            copy(
                onboardingConnectStage = OnboardingConnectStage.Failed(
                    address = address,
                    message = "Connection stopped: ${e.message ?: "check your Wi-Fi and try again."}",
                )
            )
        }
    }
}
