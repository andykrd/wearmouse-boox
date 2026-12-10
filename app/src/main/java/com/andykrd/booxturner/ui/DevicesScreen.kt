package com.andykrd.booxturner.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Chip
import androidx.wear.compose.material.ChipDefaults
import androidx.wear.compose.material.CompactChip
import androidx.wear.compose.material.Icon
import androidx.wear.compose.material.ListHeader
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.PositionIndicator
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.tooling.preview.devices.WearDevices
import com.andykrd.booxturner.R
import com.andykrd.booxturner.bluetooth.BtDeviceInfo
import com.andykrd.booxturner.bluetooth.ConnectionState
import com.andykrd.booxturner.bluetooth.HidManagerState

@Composable
fun DevicesScreen(
    hidState: HidManagerState,
    onConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
    onPair: (String) -> Unit,
    onMakeDiscoverable: () -> Unit,
    onToggleScan: () -> Unit,
    onBack: () -> Unit
) {
    val listState = rememberScalingLazyListState()
    val connectedAddress = (hidState.connectionState as? ConnectionState.Connected)?.address
    val connectingAddress = (hidState.connectionState as? ConnectionState.Connecting)?.address

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        positionIndicator = { PositionIndicator(scalingLazyListState = listState) }
    ) {
        ScalingLazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item {
                CompactChip(
                    onClick = onBack,
                    label = { Text("Reader", fontSize = 12.sp) },
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Back"
                        )
                    },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF1E293B))
                )
            }

            if (!hidState.isBluetoothEnabled) {
                item {
                    Text(
                        text = "Bluetooth is OFF.\nEnable Bluetooth on watch.",
                        color = Color(0xFFF87171),
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            if (hidState.connectionState is ConnectionState.Connected) {
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onDisconnect,
                        label = { Text("Disconnect") },
                        secondaryLabel = { Text(hidState.connectionState.name) },
                        icon = { Icon(painterResource(R.drawable.ic_link_off), contentDescription = null) },
                        colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF3F1D2B))
                    )
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onMakeDiscoverable,
                    label = { Text("Make visible") },
                    secondaryLabel = { Text("Pair from Boox BT") },
                    icon = { Icon(painterResource(R.drawable.ic_visibility), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF0C2D48))
                )
            }

            item {
                ListHeader {
                    Text("Paired devices", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
            }

            if (hidState.bondedDevices.isEmpty()) {
                item {
                    Text(
                        text = "No paired devices yet",
                        color = Color(0xFF64748B),
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                items(hidState.bondedDevices, key = { "bonded_${it.address}" }) { dev ->
                    val isDevConnected = dev.address == connectedAddress
                    val isDevConnecting = dev.address == connectingAddress
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (isDevConnected) {
                                onBack()
                            } else {
                                onConnect(dev.address)
                            }
                        },
                        label = {
                            Text(
                                text = dev.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isDevConnected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        secondaryLabel = {
                            Text(
                                text = when {
                                    isDevConnected -> "Connected"
                                    isDevConnecting -> "Connecting…"
                                    else -> "Tap to connect"
                                },
                                color = when {
                                    isDevConnected -> Color(0xFF4ADE80)
                                    isDevConnecting -> Color(0xFFFBBF24)
                                    else -> Color(0xFF94A3B8)
                                }
                            )
                        },
                        icon = {
                            Icon(
                                painter = painterResource(
                                    if (isDevConnected) {
                                        R.drawable.ic_bluetooth_connected
                                    } else {
                                        R.drawable.ic_bluetooth
                                    }
                                ),
                                contentDescription = null,
                                tint = if (isDevConnected) Color(0xFF4ADE80) else Color.White
                            )
                        },
                        colors = ChipDefaults.secondaryChipColors(
                            backgroundColor = if (isDevConnected) Color(0xFF0F291E) else Color(0xFF111827)
                        )
                    )
                }
            }

            item {
                ListHeader {
                    Text("Scan nearby", color = Color(0xFF94A3B8), fontSize = 11.sp)
                }
            }

            item {
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onToggleScan,
                    label = { Text(if (hidState.isDiscovering) "Stop scan" else "Scan devices") },
                    secondaryLabel = {
                        Text(if (hidState.isDiscovering) "Searching…" else "Find Boox Go 7")
                    },
                    icon = { Icon(painterResource(R.drawable.ic_bluetooth_scan), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }

            items(hidState.discoveredDevices, key = { "found_${it.address}" }) { dev ->
                Chip(
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !dev.isBonding,
                    onClick = { onPair(dev.address) },
                    label = {
                        Text(
                            text = dev.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    secondaryLabel = {
                        Text(if (dev.isBonding) "Pairing…" else "Tap to pair")
                    },
                    icon = { Icon(painterResource(R.drawable.ic_bluetooth), contentDescription = null) },
                    colors = ChipDefaults.secondaryChipColors(backgroundColor = Color(0xFF111827))
                )
            }
        }
    }
}

@Preview(device = WearDevices.LARGE_ROUND, showSystemUi = true, name = "Devices")
@Composable
fun DevicesScreenPreview() {
    MaterialTheme {
        DevicesScreen(
            hidState = HidManagerState(
                isBluetoothEnabled = true,
                isHidAppRegistered = true,
                connectionState = ConnectionState.Connected("11:22:33", "BOOX Go 7"),
                bondedDevices = listOf(
                    BtDeviceInfo("11:22:33", "BOOX Go 7", isBonded = true),
                    BtDeviceInfo("44:55:66", "Galaxy S26 Ultra", isBonded = true)
                )
            ),
            onConnect = {},
            onDisconnect = {},
            onPair = {},
            onMakeDiscoverable = {},
            onToggleScan = {},
            onBack = {}
        )
    }
}
