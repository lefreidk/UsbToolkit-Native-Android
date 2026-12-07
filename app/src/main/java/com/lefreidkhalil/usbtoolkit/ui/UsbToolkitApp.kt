package com.lefreidkhalil.usbtoolkit.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lefreidkhalil.usbtoolkit.engine.VentoyBuilder
import com.lefreidkhalil.usbtoolkit.engine.WueXmlBuilder
import com.lefreidkhalil.usbtoolkit.ui.theme.UsbColors

@Composable
fun UsbToolkitApp(viewModel: UsbToolkitViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val isoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.inspectIso(uri)
    }

    val ventoyIsoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) viewModel.addIsoToVentoyQueue(uri)
    }

    val bgPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.updateVentoy { it.copy(customBgUri = uri) }
        }
    }

    val ventoyZipSaveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportVentoyPack(uri)
    }

    Scaffold(
        containerColor = UsbColors.Bg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(UsbColors.Lime),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Upload,
                            contentDescription = null,
                            tint = UsbColors.LimeDarkText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "UsbToolkit",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = UsbColors.Text
                        )
                        Text(
                            text = "DEVICE CONTROL CENTER",
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.2.sp,
                            color = UsbColors.Muted
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { viewModel.refreshDrives() },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(UsbColors.Surface)
                            .border(1.dp, UsbColors.Line, RoundedCornerShape(11.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CenterFocusWeak,
                            contentDescription = "Scan USB",
                            tint = UsbColors.Text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { viewModel.selectTab(NavDestination.Settings) },
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(UsbColors.Surface)
                            .border(1.dp, UsbColors.Line, RoundedCornerShape(11.dp))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings",
                            tint = UsbColors.Text,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = UsbColors.NavBg,
                tonalElevation = 0.dp
            ) {
                val items = listOf(
                    Triple(NavDestination.Home, "Home", Icons.Outlined.GridView),
                    Triple(NavDestination.Bootable, "Bootable", Icons.Outlined.Upload),
                    Triple(NavDestination.Devices, "Devices", Icons.Outlined.Usb),
                    Triple(NavDestination.Settings, "Settings", Icons.Outlined.Settings)
                )
                items.forEach { (dest, label, icon) ->
                    val selected = state.activeTab == dest
                    NavigationBarItem(
                        selected = selected,
                        onClick = { viewModel.selectTab(dest) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = UsbColors.Lime,
                            selectedTextColor = UsbColors.Lime,
                            unselectedIconColor = UsbColors.Muted,
                            unselectedTextColor = UsbColors.Muted,
                            indicatorColor = UsbColors.LimeContainer
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (state.activeTab) {
                NavDestination.Home -> {
                    item { GreetingHeader(driveCount = state.drives.size) }
                    item {
                        ActiveDriveCard(
                            state = state,
                            onClick = { viewModel.selectTab(NavDestination.Devices) }
                        )
                    }
                    item {
                        QuickToolsGrid(
                            onOpenBootable = {
                                viewModel.setEngineKind(BootEngineKind.RufusSingle)
                                viewModel.setWizardStep(1)
                                viewModel.selectTab(NavDestination.Bootable)
                            },
                            onOpenDevices = { viewModel.selectTab(NavDestination.Devices) },
                            onOpenHash = {
                                viewModel.setEngineKind(BootEngineKind.RufusSingle)
                                viewModel.selectTab(NavDestination.Bootable)
                            },
                            onOpenVentoy = {
                                viewModel.setEngineKind(BootEngineKind.VentoyMultiBoot)
                                viewModel.selectTab(NavDestination.Bootable)
                            }
                        )
                    }
                    item {
                        BootableSetupCard(
                            state = state,
                            onPickIso = { isoPickerLauncher.launch(arrayOf("*/*")) },
                            onStepChange = { viewModel.setWizardStep(it) },
                            onPartitionChange = { viewModel.setPartitionScheme(it) },
                            onTargetChange = { viewModel.setTargetSystem(it) },
                            onFsChange = { viewModel.setFileSystem(it) },
                            onFlash = { viewModel.startUsbFlash() },
                            onCancelFlash = { viewModel.cancelUsbFlash() },
                            onWueChange = { viewModel.updateWue(it) }
                        )
                    }
                    item { ActivityLogCard(state.activityLog) }
                }

                NavDestination.Bootable -> {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(UsbColors.Surface)
                                .border(1.dp, UsbColors.Line, RoundedCornerShape(12.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf(
                                BootEngineKind.RufusSingle to "Rufus Single ISO",
                                BootEngineKind.VentoyMultiBoot to "Ventoy + Boot BG"
                            ).forEach { (kind, label) ->
                                val active = state.engineKind == kind
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (active) UsbColors.Lime else Color.Transparent)
                                        .clickable { viewModel.setEngineKind(kind) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) UsbColors.LimeDarkText else UsbColors.Muted
                                    )
                                }
                            }
                        }
                    }

                    if (state.engineKind == BootEngineKind.VentoyMultiBoot) {
                        item {
                            VentoyNativeStudioCard(
                                state = state,
                                drawables = viewModel.bootBgDrawables,
                                onSelectPreset = { idx ->
                                    viewModel.updateVentoy { it.copy(selectedPresetIndex = idx, customBgUri = null) }
                                },
                                onPickCustomBg = { bgPickerLauncher.launch(arrayOf("image/*")) },
                                onAddIso = { ventoyIsoPickerLauncher.launch(arrayOf("*/*")) },
                                onExportPack = { ventoyZipSaveLauncher.launch("UsbToolkit-Ventoy-Pack.zip") }
                            )
                        }
                        item {
                            SurfaceCard {
                                Text("ventoy.json Preview", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = UsbColors.Text)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = VentoyBuilder.buildVentoyJson(state.ventoyConfig),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    color = UsbColors.Muted
                                )
                            }
                        }
                    } else {
                        item {
                            BootableSetupCard(
                                state = state,
                                onPickIso = { isoPickerLauncher.launch(arrayOf("*/*")) },
                                onStepChange = { viewModel.setWizardStep(it) },
                                onPartitionChange = { viewModel.setPartitionScheme(it) },
                                onTargetChange = { viewModel.setTargetSystem(it) },
                                onFsChange = { viewModel.setFileSystem(it) },
                                onFlash = { viewModel.startUsbFlash() },
                                onCancelFlash = { viewModel.cancelUsbFlash() },
                                onWueChange = { viewModel.updateWue(it) }
                            )
                        }
                        item {
                            IsoAndHashCard(
                                state = state,
                                onComputeHash = { viewModel.startChecksums() },
                                onCancelHash = { viewModel.cancelChecksums() }
                            )
                        }
                        item {
                            SurfaceCard {
                                Text("autounattend.xml (WUE)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = UsbColors.Text)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = WueXmlBuilder.build(state.wueConfig),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    lineHeight = 14.sp,
                                    color = UsbColors.Muted
                                )
                            }
                        }
                    }
                }

                NavDestination.Devices -> {
                    item {
                        DevicesCard(
                            state = state,
                            onScan = { viewModel.refreshDrives() },
                            onSelect = { viewModel.selectDrive(it) },
                            onRequestPermission = { viewModel.requestUsbPermission(it) }
                        )
                    }
                }

                NavDestination.Settings -> {
                    item {
                        SurfaceCard {
                            Text(
                                "UsbToolkit Native Android",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = UsbColors.Text
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Developer: Lefreid Khalil · Kotlin + Jetpack Compose + Ventoy + UsbManager SCSI",
                                fontSize = 12.sp,
                                color = UsbColors.Muted
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Reference Core: Rufus 4.17 & Ventoy MultiBoot",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = UsbColors.Lime
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VentoyNativeStudioCard(
    state: UsbToolkitUiState,
    drawables: List<Int>,
    onSelectPreset: (Int) -> Unit,
    onPickCustomBg: () -> Unit,
    onAddIso: () -> Unit,
    onExportPack: () -> Unit
) {
    var selectedMenuIdx by remember { mutableIntStateOf(0) }
    val presetDrawable = drawables.getOrElse(state.ventoyConfig.selectedPresetIndex) { drawables.first() }

    SurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Ventoy Visual Boot Screen", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = UsbColors.Text)
                Text("${state.ventoyConfig.gfxMode} · ${state.ventoyConfig.dataFileSystem}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = UsbColors.Muted)
            }
            TextButton(onClick = onPickCustomBg) {
                Text("Custom BG", color = UsbColors.Lime)
            }
        }

        Spacer(Modifier.height(10.dp))

        // 16:9 Native GRUB2 / Ventoy Boot Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .border(1.dp, UsbColors.Line, RoundedCornerShape(12.dp))
        ) {
            Image(
                painter = painterResource(id = presetDrawable),
                contentDescription = "Ventoy Boot Background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x990B0F12))
                    .padding(14.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = state.ventoyConfig.title,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = UsbColors.Text
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xBB0B0F12))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        state.ventoyConfig.isoQueue.forEachIndexed { idx, item ->
                            val selected = idx == selectedMenuIdx
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedMenuIdx = idx }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${if (selected) "▶" else "·"} ${item.alias}",
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) UsbColors.Lime else UsbColors.Text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(item.sizeLabel, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = UsbColors.Muted)
                            }
                        }
                    }
                    Text(
                        text = "Enter: Boot · F1: Memdisk · F3: TreeView",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        color = UsbColors.Muted
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Obsidian", "Circuit", "Aurora").forEachIndexed { idx, name ->
                val active = state.ventoyConfig.selectedPresetIndex == idx && state.ventoyConfig.customBgUri == null
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) UsbColors.LimeContainer else Color(0xFF0E1419))
                        .border(1.dp, if (active) UsbColors.Lime else UsbColors.Line, RoundedCornerShape(10.dp))
                        .clickable { onSelectPreset(idx) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(name, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) UsbColors.Lime else UsbColors.Text)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onAddIso,
                modifier = Modifier.height(44.dp),
                shape = RoundedCornerShape(11.dp),
                border = BorderStroke(1.dp, UsbColors.Line)
            ) {
                Text("+ Add ISO", color = UsbColors.Text, fontSize = 11.sp)
            }
            Button(
                onClick = onExportPack,
                modifier = Modifier.weight(1f).height(44.dp),
                shape = RoundedCornerShape(11.dp),
                colors = ButtonDefaults.buttonColors(containerColor = UsbColors.Lime, contentColor = UsbColors.LimeDarkText)
            ) {
                Text("Export Ventoy Pack (.zip)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            }
        }

        state.ventoyStatus?.let { msg ->
            Spacer(Modifier.height(8.dp))
            Text(msg, fontSize = 11.sp, color = UsbColors.Lime)
        }
    }
}

@Composable
private fun GreetingHeader(driveCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "YOUR USB WORKSPACE",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                letterSpacing = 1.4.sp,
                color = UsbColors.Lime
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "UsbToolkit OTG",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = UsbColors.Text
            )
            Text(
                text = "Native Android USB & Ventoy control by Lefreid Khalil.",
                fontSize = 12.sp,
                color = UsbColors.Muted
            )
        }
        Text(
            text = if (driveCount > 0) "$driveCount OTG READY" else "NO OTG DRIVE",
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            color = UsbColors.Lime
        )
    }
}

@Composable
private fun ActiveDriveCard(state: UsbToolkitUiState, onClick: () -> Unit) {
    val drive = state.drives.firstOrNull { it.id == state.selectedDriveId }
    val gradient = Brush.linearGradient(
        colors = listOf(Color(0xFF1B2922), Color(0xFF131D1D), Color(0xFF142029))
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(gradient)
            .border(1.dp, Color(0xFF35483A), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF293A2C)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Outlined.Usb, contentDescription = null, tint = UsbColors.Lime)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = drive?.label ?: "Connect a USB OTG Flash Drive",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = UsbColors.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (drive != null)
                            "${drive.vendorIdHex}:${drive.productIdHex} · ${drive.blockSize}B sectors"
                        else
                            "Attach OTG drive to read SCSI READ CAPACITY(10)",
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = UsbColors.Muted
                    )
                }
                Text(
                    text = if (drive?.hasPermission == true) "GRANTED" else "STANDBY",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = UsbColors.Lime
                )
            }
            Spacer(Modifier.height(14.dp))
            val totalGb = (drive?.totalBytes ?: 0L) / (1024.0 * 1024.0 * 1024.0)
            Text(
                text = if (totalGb > 0) "Detected capacity: ${"%.2f".format(totalGb)} GB" else "Awaiting OTG storage capacity",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                color = UsbColors.Text
            )
        }
    }
}

@Composable
private fun QuickToolsGrid(
    onOpenBootable: () -> Unit,
    onOpenDevices: () -> Unit,
    onOpenHash: () -> Unit,
    onOpenVentoy: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickToolTile("Bootable USB", "GPT, UEFI & raw write", Icons.Outlined.Upload, UsbColors.Lime, UsbColors.LimeContainer, onOpenBootable, Modifier.weight(1f))
            QuickToolTile("USB Manager", "OTG & SCSI blocks", Icons.Outlined.HardDrive, UsbColors.Blue, UsbColors.BlueContainer, onOpenDevices, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickToolTile("ISO & Hash", "ISO-9660 & SHA-256", Icons.Outlined.VerifiedUser, UsbColors.Blue, UsbColors.BlueContainer, onOpenHash, Modifier.weight(1f))
            QuickToolTile("Ventoy Boot", "Multi-ISO + Boot BG", Icons.Outlined.Layers, UsbColors.Lime, UsbColors.LimeContainer, onOpenVentoy, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickToolTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    iconBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        color = UsbColors.Surface,
        border = BorderStroke(1.dp, UsbColors.Line)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(17.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(title, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = UsbColors.Text)
            Text(subtitle, fontSize = 10.sp, color = UsbColors.Muted)
        }
    }
}

@Composable
private fun BootableSetupCard(
    state: UsbToolkitUiState,
    onPickIso: () -> Unit,
    onStepChange: (Int) -> Unit,
    onPartitionChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onFsChange: (String) -> Unit,
    onFlash: () -> Unit,
    onCancelFlash: () -> Unit,
    onWueChange: ((com.lefreidkhalil.usbtoolkit.engine.WueConfig) -> com.lefreidkhalil.usbtoolkit.engine.WueConfig) -> Unit
) {
    SurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bootable USB setup", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = UsbColors.Text)
            Text("0${state.wizardStep} / 03", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = UsbColors.Muted)
        }

        Spacer(Modifier.height(12.dp))

        when (state.wizardStep) {
            1 -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(Color(0xFF0D1318))
                        .border(1.dp, UsbColors.Line, RoundedCornerShape(11.dp))
                        .clickable { onPickIso() }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, tint = UsbColors.Blue)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.isoInspection?.fileName ?: "Select ISO / IMG image",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = UsbColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.isoInspection?.detectedOsHint ?: "Tap to inspect local image",
                            fontSize = 10.sp,
                            color = UsbColors.Muted
                        )
                    }
                    Text("CHANGE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = UsbColors.Lime)
                }

                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptionBox("Partition scheme", state.partitionScheme, Modifier.weight(1f)) {
                        onPartitionChange(if (state.partitionScheme == "GPT") "MBR" else "GPT")
                    }
                    OptionBox("Target system", state.targetSystem, Modifier.weight(1f)) {
                        onTargetChange(if (state.targetSystem == "UEFI") "BIOS or UEFI" else "UEFI")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptionBox("File system", state.fileSystem, Modifier.weight(1f)) {
                        onFsChange(
                            when (state.fileSystem) {
                                "NTFS" -> "FAT32"
                                "FAT32" -> "exFAT"
                                else -> "NTFS"
                            }
                        )
                    }
                    OptionBox("Cluster size", state.clusterSize, Modifier.weight(1f)) {}
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { onStepChange(2) },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(11.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = UsbColors.Lime, contentColor = UsbColors.LimeDarkText)
                ) {
                    Text("CONTINUE", fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    Spacer(Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                }
            }

            2 -> {
                WueToggle("Bypass TPM 2.0, Secure Boot & 4GB RAM", state.wueConfig.bypassTpmSecureBootRam) { checked ->
                    onWueChange { it.copy(bypassTpmSecureBootRam = checked) }
                }
                WueToggle("Bypass online Microsoft account (BypassNRO)", state.wueConfig.bypassMicrosoftAccount) { checked ->
                    onWueChange { it.copy(bypassMicrosoftAccount = checked) }
                }
                WueToggle("Disable telemetry & BitLocker encryption", state.wueConfig.disableTelemetry) { checked ->
                    onWueChange { it.copy(disableTelemetry = checked, disableBitlocker = checked) }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onStepChange(1) },
                        modifier = Modifier.height(46.dp),
                        shape = RoundedCornerShape(11.dp),
                        border = BorderStroke(1.dp, UsbColors.Line)
                    ) {
                        Text("BACK", color = UsbColors.Text)
                    }
                    Button(
                        onClick = { onStepChange(3) },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = UsbColors.Lime, contentColor = UsbColors.LimeDarkText)
                    ) {
                        Text("CONTINUE", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            else -> {
                if (state.isFlashing) {
                    LinearProgressIndicator(
                        progress = { state.flashProgress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                        color = UsbColors.Lime,
                        trackColor = UsbColors.Surface3
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("${state.flashStatus ?: "Writing…"} (${state.flashProgress}%)", fontSize = 11.sp, color = UsbColors.Lime)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onCancelFlash,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        border = BorderStroke(1.dp, UsbColors.Red)
                    ) {
                        Text("ABORT WRITE", color = UsbColors.Red)
                    }
                } else {
                    Text(
                        text = state.flashStatus ?: "Ready to stream image via SCSI WRITE(10) to granted OTG drive.",
                        fontSize = 12.sp,
                        color = UsbColors.Muted
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onStepChange(2) },
                            modifier = Modifier.height(46.dp),
                            shape = RoundedCornerShape(11.dp),
                            border = BorderStroke(1.dp, UsbColors.Line)
                        ) {
                            Text("BACK", color = UsbColors.Text)
                        }
                        Button(
                            onClick = onFlash,
                            enabled = state.isoInspection != null && state.selectedDriveId != null,
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(11.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = UsbColors.Lime, contentColor = UsbColors.LimeDarkText)
                        ) {
                            Text("START OTG WRITE", fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = "Notice: Writing an image erases all data on the target USB drive.",
            fontSize = 11.sp,
            color = UsbColors.Amber
        )
    }
}

@Composable
private fun OptionBox(label: String, value: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0E1419))
            .border(1.dp, UsbColors.Line, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(10.dp)
    ) {
        Text(label, fontSize = 10.sp, color = UsbColors.Muted)
        Spacer(Modifier.height(3.dp))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = UsbColors.Text)
    }
}

@Composable
private fun WueToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF0E1419))
            .border(1.dp, UsbColors.Line, RoundedCornerShape(10.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 11.sp, color = UsbColors.Text, modifier = Modifier.weight(1f))
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = CheckboxDefaults.colors(checkedColor = UsbColors.Lime, checkmarkColor = UsbColors.LimeDarkText)
        )
    }
}

@Composable
private fun IsoAndHashCard(
    state: UsbToolkitUiState,
    onComputeHash: () -> Unit,
    onCancelHash: () -> Unit
) {
    SurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Checksums (MD5 / SHA-256)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = UsbColors.Text)
            if (state.isHashing) {
                TextButton(onClick = onCancelHash) { Text("Cancel (${state.hashProgress}%)", color = UsbColors.Red) }
            } else {
                TextButton(
                    onClick = onComputeHash,
                    enabled = state.isoInspection != null
                ) {
                    Text("Compute", color = UsbColors.Lime)
                }
            }
        }
        state.checksumResult?.let { res ->
            Spacer(Modifier.height(8.dp))
            Text("SHA-256: ${res.sha256}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = UsbColors.Text)
            Spacer(Modifier.height(4.dp))
            Text("MD5: ${res.md5}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = UsbColors.Muted)
        }
    }
}

@Composable
private fun DevicesCard(
    state: UsbToolkitUiState,
    onScan: () -> Unit,
    onSelect: (String) -> Unit,
    onRequestPermission: (String) -> Unit
) {
    SurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("OTG USB Drives", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = UsbColors.Text)
            TextButton(onClick = onScan) { Text("Scan", color = UsbColors.Lime) }
        }
        Spacer(Modifier.height(8.dp))
        if (state.drives.isEmpty()) {
            Text(
                "No USB Mass Storage device attached. Connect an OTG flash drive.",
                fontSize = 12.sp,
                color = UsbColors.Muted
            )
        } else {
            state.drives.forEach { d ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1419))
                        .border(1.dp, if (d.id == state.selectedDriveId) UsbColors.Lime else UsbColors.Line, RoundedCornerShape(10.dp))
                        .clickable { onSelect(d.id) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(d.label, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = UsbColors.Text)
                        Text("${d.vendorIdHex}:${d.productIdHex} · ${d.endpointsCount} EP", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = UsbColors.Muted)
                    }
                    if (!d.hasPermission) {
                        TextButton(onClick = { onRequestPermission(d.deviceName) }) {
                            Text("Grant OTG", color = UsbColors.Amber)
                        }
                    } else {
                        Text("READY", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = UsbColors.Lime)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogCard(entries: List<ActivityEntry>) {
    SurfaceCard {
        Text("Recent activity", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = UsbColors.Text)
        Spacer(Modifier.height(8.dp))
        entries.take(4).forEach { entry ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.title, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = UsbColors.Text)
                    Text(entry.detail, fontSize = 10.sp, color = UsbColors.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(entry.timeLabel, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = UsbColors.Muted)
            }
        }
    }
}

@Composable
private fun SurfaceCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = UsbColors.Surface,
        border = BorderStroke(1.dp, UsbColors.Line)
    ) {
        Column(modifier = Modifier.padding(15.dp), content = content)
    }
}
