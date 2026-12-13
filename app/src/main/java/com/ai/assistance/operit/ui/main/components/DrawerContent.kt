package com.ai.assistance.operit.ui.main.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ai.assistance.operit.R
import com.ai.assistance.operit.core.tools.AIToolHandler
import com.ai.assistance.operit.core.tools.packTool.PackageManager
import com.ai.assistance.operit.core.tools.system.AndroidPermissionLevel
import com.ai.assistance.operit.core.tools.system.ShizukuAuthorizer
import com.ai.assistance.operit.core.tools.system.action.ActionListenerFactory
import com.ai.assistance.operit.data.preferences.UserPreferencesManager
import com.ai.assistance.operit.data.preferences.androidPermissionPreferences
import com.ai.assistance.operit.data.repository.WorkflowRepository
import com.ai.assistance.operit.ui.common.NavItem
import com.ai.assistance.operit.ui.features.annualreport.AnnualReportEdition
import com.ai.assistance.operit.ui.features.annualreport.entry.AnnualReportEntryBadge
import com.ai.assistance.operit.ui.features.annualreport.entry.isAnnualReportDark
import com.ai.assistance.operit.ui.main.screens.ScreenRouteRegistry
import com.ai.assistance.operit.ui.main.navigation.NavigationEntrySpec
import com.ai.assistance.operit.ui.main.screens.Screen
import com.ai.assistance.operit.ui.theme.liquidGlass
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class SidebarPermissionStatus(
        val badgeTextResId: Int
)

private suspend fun resolveSidebarPermissionStatus(
        context: android.content.Context,
        preferredPermissionLevel: AndroidPermissionLevel?
): SidebarPermissionStatus {
        return when (preferredPermissionLevel) {
                null,
                AndroidPermissionLevel.STANDARD ->
                        SidebarPermissionStatus(
                                badgeTextResId = R.string.sidebar_status_normal
                        )
                AndroidPermissionLevel.DEBUGGER ->
                        when {
                                !ShizukuAuthorizer.isShizukuInstalled(context) ->
                                        SidebarPermissionStatus(
                                                badgeTextResId = R.string.status_not_installed
                                        )
                                !ShizukuAuthorizer.isShizukuServiceRunning() ->
                                        SidebarPermissionStatus(
                                                badgeTextResId = R.string.status_not_running
                                        )
                                ShizukuAuthorizer.hasShizukuPermission() ->
                                        SidebarPermissionStatus(
                                                badgeTextResId = R.string.sidebar_status_normal
                                        )
                                else ->
                                        SidebarPermissionStatus(
                                                badgeTextResId = R.string.unauthorized
                                        )
                        }
                AndroidPermissionLevel.ACCESSIBILITY,
                AndroidPermissionLevel.ADMIN,
                AndroidPermissionLevel.ROOT -> {
                        val permissionStatus =
                                ActionListenerFactory.getListener(context, preferredPermissionLevel)
                                        .hasPermission()
                        SidebarPermissionStatus(
                                badgeTextResId =
                                        if (permissionStatus.granted) {
                                                R.string.sidebar_status_normal
                                        } else {
                                                R.string.unauthorized
                                        }
                        )
                }
        }
}

/** Content for the expanded navigation drawer */
@Composable
fun DrawerContent(
        navItems: List<NavItem>,
        pluginEntries: List<NavigationEntrySpec>,
        selectedItem: NavItem?,
        selectedRouteId: String,
        isNetworkAvailable: Boolean,
        networkType: String,
        appearance: NavigationDrawerAppearance,
        topContentPadding: Dp? = null,
        scope: CoroutineScope,
        drawerState: androidx.compose.material3.DrawerState,
        onScreenSelected: (Screen) -> Unit,
        onNavigationEntrySelected: (NavigationEntrySpec) -> Unit
) {
        val context = LocalContext.current
        val userPreferencesManager = remember(context) { UserPreferencesManager.getInstance(context) }
        val softwareIdentity by
                userPreferencesManager.softwareIdentity.collectAsState(
                        initial = UserPreferencesManager.SOFTWARE_IDENTITY_OPERIT
                )
        val preferredPermissionLevel by
                androidPermissionPreferences.preferredPermissionLevelFlow.collectAsState(initial = null)
        val drawerBrandName =
                if (softwareIdentity == UserPreferencesManager.SOFTWARE_IDENTITY_LINGSHU) {
                        context.getString(R.string.software_identity_option_lingshu)
                } else {
                        context.getString(R.string.software_identity_option_operit)
                }
        val bottomInset =
                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val resolvedTopContentPadding =
                topContentPadding ?:
                WindowInsets.statusBars.union(WindowInsets.displayCutout).asPaddingValues().calculateTopPadding()
        val fixedBottomItems = remember {
                setOf(NavItem.Settings, NavItem.Help, NavItem.About)
        }
        val quickActionItems = remember {
                setOf(NavItem.Packages, NavItem.Workflow)
        }
        val packageManager = remember(context) {
                PackageManager.getInstance(context, AIToolHandler.getInstance(context))
        }
        val workflowRepository = remember(context) { WorkflowRepository(context) }
        val activePackageCount by
                produceState(initialValue = 0, selectedRouteId) {
                        value =
                                withContext(Dispatchers.IO) {
                                        packageManager.getEnabledPackageNames().size
                                }
                }
        val workflowCount by
                produceState(initialValue = 0, selectedRouteId) {
                        value =
                                withContext(Dispatchers.IO) {
                                        workflowRepository.getAllWorkflows().getOrDefault(emptyList()).size
                                }
                }
        val permissionStatus by
                produceState(
                        initialValue =
                                SidebarPermissionStatus(
                                        badgeTextResId = R.string.sidebar_status_normal
                                ),
                        selectedRouteId,
                        preferredPermissionLevel
                ) {
                        value =
                                withContext(Dispatchers.IO) {
                                        resolveSidebarPermissionStatus(
                                                context = context,
                                                preferredPermissionLevel = preferredPermissionLevel
                                        )
                                }
                }
        val primaryNavItems =
                remember(navItems) {
                        navItems.filterNot {
                                it in fixedBottomItems ||
                                        it in quickActionItems ||
                                        it == NavItem.ShizukuCommands
                        }
                }
        val handleScreenSelection: (Screen) -> Unit = { screen ->
                val shouldCloseBeforeNavigate =
                        drawerState.currentValue == DrawerValue.Open ||
                                drawerState.targetValue == DrawerValue.Open

                scope.launch {
                        if (shouldCloseBeforeNavigate) {
                                drawerState.close()
                        }
                        onScreenSelected(screen)
                }
        }
        val handleNavItemClick: (NavItem) -> Unit = { item ->
                handleScreenSelection(ScreenRouteRegistry.defaultScreenForNavItem(item))
        }
        val handleNavigationEntryClick: (NavigationEntrySpec) -> Unit = { entry ->
                val shouldCloseBeforeNavigate =
                        drawerState.currentValue == DrawerValue.Open ||
                                drawerState.targetValue == DrawerValue.Open
                scope.launch {
                        if (shouldCloseBeforeNavigate) {
                                drawerState.close()
                        }
                        onNavigationEntrySelected(entry)
                }
        }
        // 年度报告徽章只在抽屉打开时播放动画；报告页跟随应用当前的深浅色。
        val isDrawerVisible =
                drawerState.currentValue == DrawerValue.Open ||
                        drawerState.targetValue == DrawerValue.Open
        val isDarkTheme = isAnnualReportDark()
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

        Column(
                modifier =
                        Modifier.fillMaxHeight()
                                .padding(
                                        top = resolvedTopContentPadding,
                                        bottom = bottomInset
                                )
        ) {
                Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())
                ) {
                        NewSidebarTopContent(
                                selectedItem = selectedItem,
                                pluginEntries = pluginEntries,
                                selectedRouteId = selectedRouteId,
                                brandName = drawerBrandName,
                                isNetworkAvailable = isNetworkAvailable,
                                networkType = networkType,
                                appearance = appearance,
                                isDrawerVisible = isDrawerVisible,
                                isDarkTheme = isDarkTheme,
                                isLandscape = isLandscape,
                                navItems = primaryNavItems,
                                activePackageCount = activePackageCount,
                                workflowCount = workflowCount,
                                permissionStatus = permissionStatus,
                                onNavItemClick = handleNavItemClick,
                                onNavigationEntryClick = handleNavigationEntryClick
                        )
                        Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))
                }

                HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        thickness = 0.5.dp,
                        color = appearance.dividerColor.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 6.dp))

                DrawerBottomShortcutRow(
                        selectedItem = selectedItem,
                        appearance = appearance,
                        isLandscape = isLandscape,
                        onNavItemClick = handleNavItemClick
                )
        }
}

/** Content for the collapsed navigation drawer (for tablet mode) */
@Composable
fun CollapsedDrawerContent(
        navItems: List<NavItem>,
        pluginEntries: List<NavigationEntrySpec>,
        selectedItem: NavItem?,
        selectedRouteId: String,
        isNetworkAvailable: Boolean,
        appearance: NavigationDrawerAppearance,
        onScreenSelected: (Screen) -> Unit,
        onNavigationEntrySelected: (NavigationEntrySpec) -> Unit
) {
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
        val buttonSize = if (isLandscape) 32.dp else 38.dp
        val iconSize = if (isLandscape) 18.dp else 20.dp
        val itemVerticalPadding = if (isLandscape) 3.dp else 5.dp

        Column(
                modifier =
                        Modifier.fillMaxHeight()
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = if (isLandscape) 8.dp else 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
        ) {
                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                        modifier =
                                Modifier.size(buttonSize)
                                        .liquidGlass(
                                                enabled = appearance.buttonLiquidGlassEnabled,
                                                shape = CircleShape,
                                                containerColor = appearance.buttonContainerColor,
                                                shadowElevation = 5.dp,
                                                borderWidth = 0.5.dp,
                                                blurRadius = 14.dp,
                                                overlayAlphaBoost = 0.05f,
                                                enableLens = false
                                        )
                                        .clip(CircleShape),
                        color = Color.Transparent,
                        shape = CircleShape
                ) {
                        IconButton(onClick = { }) {
                                Icon(
                                        imageVector =
                                                if (isNetworkAvailable) Icons.Default.Wifi
                                                else Icons.Default.WifiOff,
                                        contentDescription = stringResource(id = R.string.network_status_label),
                                        tint = appearance.statusAvailableColor,
                                        modifier = Modifier.size(iconSize)
                                )
                        }
                }

                Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))
                HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(0.6f),
                        color = appearance.dividerColor
                )
                Spacer(modifier = Modifier.height(if (isLandscape) 8.dp else 12.dp))

                for (item in navItems) {
                        val selectedGlassOverlayColor =
                                if (selectedItem == item) {
                                        appearance.selectedContainerColor.copy(alpha = 0.18f)
                                } else {
                                        Color.Transparent
                                }
                        Surface(
                                modifier =
                                        Modifier.padding(vertical = itemVerticalPadding)
                                                .size(buttonSize)
                                                .liquidGlass(
                                                        enabled = appearance.buttonLiquidGlassEnabled,
                                                        shape = CircleShape,
                                                        containerColor =
                                                                appearance.buttonContainerColor,
                                                        shadowElevation =
                                                                if (selectedItem == item) 6.dp else 5.dp,
                                                        borderWidth = 0.5.dp,
                                                        blurRadius = 14.dp,
                                                        overlayAlphaBoost = 0.05f,
                                                        enableLens = false
                                                )
                                                .clip(CircleShape)
                                                .background(selectedGlassOverlayColor),
                                color = Color.Transparent,
                                shape = CircleShape
                        ) {
                                IconButton(
                                        onClick = {
                                                onScreenSelected(
                                                        ScreenRouteRegistry.defaultScreenForNavItem(item)
                                                )
                                        }
                                ) {
                                        Icon(
                                                imageVector = item.icon,
                                                contentDescription = stringResource(id = item.titleResId),
                                                tint =
                                                        if (selectedItem == item) {
                                                                if (appearance.buttonLiquidGlassEnabled) {
                                                                        appearance.selectedContentColor
                                                                } else {
                                                                        appearance.titleColor
                                                                }
                                                        } else {
                                                                appearance.itemColor
                                                        },
                                                modifier = Modifier.size(iconSize)
                                        )
                                }
                        }
                }

                if (pluginEntries.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider(
                                modifier = Modifier.fillMaxWidth(0.45f),
                                color = appearance.dividerColor
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        pluginEntries.forEach { entry ->
                                val selectedGlassOverlayColor =
                                        if (selectedRouteId == entry.routeId) {
                                                appearance.selectedContainerColor.copy(alpha = 0.18f)
                                        } else {
                                                Color.Transparent
                                        }
                                Surface(
                                        modifier =
                                                Modifier.padding(vertical = itemVerticalPadding)
                                                        .size(buttonSize)
                                                        .liquidGlass(
                                                                enabled = appearance.buttonLiquidGlassEnabled,
                                                                shape = CircleShape,
                                                                containerColor = appearance.buttonContainerColor,
                                                                shadowElevation =
                                                                        if (selectedRouteId == entry.routeId) 6.dp else 5.dp,
                                                                borderWidth = 0.5.dp,
                                                                blurRadius = 14.dp,
                                                                overlayAlphaBoost = 0.05f,
                                                                enableLens = false
                                                        )
                                                        .clip(CircleShape)
                                                        .background(selectedGlassOverlayColor),
                                        color = Color.Transparent,
                                        shape = CircleShape
                                ) {
                                        IconButton(onClick = { onNavigationEntrySelected(entry) }) {
                                                Icon(
                                                        imageVector = entry.icon,
                                                        contentDescription = entry.title,
                                                        tint =
                                                                if (selectedRouteId == entry.routeId) {
                                                                        if (appearance.buttonLiquidGlassEnabled) {
                                                                                appearance.selectedContentColor
                                                                        } else {
                                                                                appearance.titleColor
                                                                        }
                                                                } else {
                                                                        appearance.itemColor
                                                                },
                                                        modifier = Modifier.size(iconSize)
                                                )
                                        }
                                }
                        }
                }

                Spacer(modifier = Modifier.height(8.dp))
        }
}

@Composable
private fun NewSidebarTopContent(
        selectedItem: NavItem?,
        pluginEntries: List<NavigationEntrySpec>,
        selectedRouteId: String,
        brandName: String,
        isNetworkAvailable: Boolean,
        networkType: String,
        appearance: NavigationDrawerAppearance,
        isDrawerVisible: Boolean,
        isDarkTheme: Boolean,
        isLandscape: Boolean,
        navItems: List<NavItem>,
        activePackageCount: Int,
        workflowCount: Int,
        permissionStatus: SidebarPermissionStatus,
        onNavItemClick: (NavItem) -> Unit,
        onNavigationEntryClick: (NavigationEntrySpec) -> Unit
) {
        Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 10.dp))

        SidebarInfoCard(
                brandName = brandName,
                isNetworkAvailable = isNetworkAvailable,
                networkType = networkType,
                appearance = appearance,
                isDrawerVisible = isDrawerVisible,
                isDarkTheme = isDarkTheme,
                isLandscape = isLandscape
        )

        Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))

        Row(
                modifier =
                        Modifier.fillMaxWidth()
                                .padding(horizontal = if (isLandscape) 6.dp else 8.dp),
                horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 5.dp)
        ) {
                SidebarQuickActionCard(
                        modifier = Modifier.weight(1f),
                        icon = NavItem.Packages.icon,
                        label = stringResource(id = NavItem.Packages.titleResId),
                        badgeText = activePackageCount.toString(),
                        selected = selectedItem == NavItem.Packages,
                        appearance = appearance,
                        isLandscape = isLandscape,
                        onClick = { onNavItemClick(NavItem.Packages) }
                )
                SidebarQuickActionCard(
                        modifier = Modifier.weight(1f),
                        icon = NavItem.ShizukuCommands.icon,
                        label = stringResource(id = R.string.sidebar_permission_short),
                        badgeText = stringResource(id = permissionStatus.badgeTextResId),
                        selected = selectedItem == NavItem.ShizukuCommands,
                        appearance = appearance,
                        isLandscape = isLandscape,
                        onClick = { onNavItemClick(NavItem.ShizukuCommands) }
                )
                SidebarQuickActionCard(
                        modifier = Modifier.weight(1f),
                        icon = NavItem.Workflow.icon,
                        label = stringResource(id = NavItem.Workflow.titleResId),
                        badgeText = workflowCount.toString(),
                        selected = selectedItem == NavItem.Workflow,
                        appearance = appearance,
                        isLandscape = isLandscape,
                        onClick = { onNavItemClick(NavItem.Workflow) }
                )
        }

        Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))

        Text(
                text = stringResource(id = R.string.nav_group_ai_features),
                style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = if (isLandscape) 12.sp else 13.sp
                ),
                color = appearance.titleColor.copy(alpha = 0.82f),
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(
                        start = if (isLandscape) 10.dp else 12.dp,
                        end = 10.dp,
                        bottom = 1.dp
                )
        )

        Spacer(modifier = Modifier.height(2.dp))

        navItems.forEach { item ->
                CompactNavigationDrawerItem(
                        icon = item.icon,
                        label = stringResource(id = item.titleResId),
                        selected = selectedItem == item,
                        appearance = appearance,
                        onClick = { onNavItemClick(item) }
                )
        }
        if (pluginEntries.isNotEmpty()) {
                Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))
                Text(
                        text = stringResource(id = R.string.nav_group_plugins),
                        style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = if (isLandscape) 12.sp else 13.sp
                        ),
                        color = appearance.titleColor.copy(alpha = 0.82f),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(
                                start = if (isLandscape) 10.dp else 12.dp,
                                end = 10.dp,
                                bottom = 1.dp
                        )
                )
                Spacer(modifier = Modifier.height(2.dp))
                pluginEntries.forEach { entry ->
                        CompactNavigationDrawerItem(
                                icon = entry.icon,
                                label = entry.title,
                                selected = selectedRouteId == entry.routeId,
                                appearance = appearance,
                                onClick = { onNavigationEntryClick(entry) }
                        )
                }
        }
}

@Composable
private fun SidebarInfoCard(
        brandName: String,
        isNetworkAvailable: Boolean,
        networkType: String,
        appearance: NavigationDrawerAppearance,
        isDrawerVisible: Boolean,
        isDarkTheme: Boolean,
        isLandscape: Boolean
) {
        // 解锁时刻之前入口不出现，头部版面和没有年度报告时一致。判断依赖当前时间，所以随抽屉开合重算：
        // 只算一次的话，应用常驻着跨过解锁时刻，入口要等进程重建才会出现。
        val annualReportUnlocked = remember(isDrawerVisible) { AnnualReportEdition.isUnlocked() }
        // 品牌名和网络状态在左，年度报告入口徽章占据右侧的剩余空间。
        Row(
                modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                                horizontal = if (isLandscape) 8.dp else 12.dp,
                                vertical = 2.dp
                        ),
                verticalAlignment = Alignment.CenterVertically
        ) {
                if (isLandscape && !annualReportUnlocked) {
                        Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                        ) {
                                Text(
                                        text = brandName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 15.sp,
                                                letterSpacing = 0.2.sp
                                        ),
                                        color = appearance.titleColor,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                        shape = RoundedCornerShape(50),
                                        color = appearance.statusAvailableColor.copy(alpha = 0.12f)
                                ) {
                                        Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                                Box(
                                                        modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                        if (isNetworkAvailable) Color(0xFF4CAF50)
                                                                        else Color(0xFFEF5350)
                                                                )
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Icon(
                                                        imageVector =
                                                                if (isNetworkAvailable) Icons.Default.Wifi else Icons.Default.WifiOff,
                                                        contentDescription = stringResource(id = R.string.network_status_label),
                                                        tint = appearance.statusAvailableColor,
                                                        modifier = Modifier.size(11.dp)
                                                )
                                                Spacer(modifier = Modifier.width(2.dp))
                                                Text(
                                                        text = networkType,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        color = appearance.statusAvailableColor,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1
                                                )
                                        }
                                }
                        }
                } else {
                        Column(
                                modifier = Modifier.padding(vertical = 2.dp)
                        ) {
                                Text(
                                        text = brandName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                                fontSize = 18.sp,
                                                letterSpacing = 0.3.sp
                                        ),
                                        color = appearance.titleColor,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Surface(
                                        shape = RoundedCornerShape(50),
                                        color = appearance.statusAvailableColor.copy(alpha = 0.12f)
                                ) {
                                        Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                                Box(
                                                        modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(
                                                                        if (isNetworkAvailable) Color(0xFF4CAF50)
                                                                        else Color(0xFFEF5350)
                                                                )
                                                )
                                                Spacer(modifier = Modifier.width(5.dp))
                                                Icon(
                                                        imageVector =
                                                                if (isNetworkAvailable) Icons.Default.Wifi else Icons.Default.WifiOff,
                                                        contentDescription = stringResource(id = R.string.network_status_label),
                                                        tint = appearance.statusAvailableColor,
                                                        modifier = Modifier.size(13.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text(
                                                        text = networkType,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = appearance.statusAvailableColor,
                                                        fontWeight = FontWeight.Medium,
                                                        maxLines = 1
                                                )
                                        }
                                }
                        }
                        if (annualReportUnlocked) {
                                Spacer(modifier = Modifier.width(6.dp))
                                AnnualReportEntryBadge(
                                        active = isDrawerVisible,
                                        dark = isDarkTheme,
                                        modifier = Modifier.weight(1f).height(if (isLandscape) 64.dp else 72.dp)
                                )
                        }
                }
        }
}

@Composable
private fun SidebarQuickActionCard(
        modifier: Modifier = Modifier,
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        label: String,
        badgeText: String,
        selected: Boolean,
        appearance: NavigationDrawerAppearance,
        isLandscape: Boolean,
        onClick: () -> Unit
) {
        val cardHeight = if (isLandscape) 48.dp else 60.dp
        val itemShape = RoundedCornerShape(10.dp)
        val selectedGlassOverlayColor =
                if (selected) {
                        appearance.selectedContainerColor.copy(alpha = 0.18f)
                } else {
                        Color.Transparent
                }
        val accentColor = appearance.selectedContentColor
        Surface(
                modifier =
                        modifier.height(cardHeight)
                                .liquidGlass(
                                        enabled = appearance.buttonLiquidGlassEnabled,
                                        shape = itemShape,
                                        containerColor = appearance.buttonContainerColor,
                                        shadowElevation = if (selected) 4.dp else 2.dp,
                                        borderWidth = 0.5.dp,
                                        blurRadius = 16.dp,
                                        overlayAlphaBoost = 0.04f,
                                        enableLens = false
                                )
                                .clip(itemShape)
                                .background(selectedGlassOverlayColor),
                onClick = onClick,
                color =
                        if (appearance.buttonLiquidGlassEnabled) {
                                Color.Transparent
                        } else if (selected) {
                                appearance.selectedContainerColor
                        } else {
                                Color.Transparent
                        },
                shape = itemShape
        ) {
                Box(modifier = Modifier.fillMaxWidth().height(cardHeight)) {
                        if (selected) {
                                Box(
                                        modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth(0.5f)
                                                .height(2.dp)
                                                .padding(bottom = 3.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(accentColor.copy(alpha = 0.7f))
                                )
                        }
                        SidebarQuickActionBadge(
                                text = badgeText,
                                appearance = appearance,
                                selected = selected,
                                modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 2.dp, end = 2.dp)
                        )
                        Column(
                                modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(
                                                start = 2.dp,
                                                end = 2.dp,
                                                bottom = if (isLandscape) 3.dp else 6.dp
                                        ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                        ) {
                                Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint =
                                                if (selected) appearance.selectedContentColor
                                                else appearance.itemColor,
                                        modifier = Modifier.size(if (isLandscape) 15.dp else 18.dp)
                                )
                                Spacer(modifier = Modifier.height(if (isLandscape) 1.dp else 3.dp))
                                Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = if (isLandscape) 10.sp else 11.sp,
                                                letterSpacing = 0.sp
                                        ),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color =
                                                if (selected) appearance.selectedContentColor
                                                else appearance.itemColor,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                )
                        }
                }
        }
}

@Composable
private fun SidebarQuickActionBadge(
        text: String,
        appearance: NavigationDrawerAppearance,
        selected: Boolean,
        modifier: Modifier = Modifier
) {
        Surface(
                modifier = modifier,
                shape = RoundedCornerShape(50),
                color =
                        if (selected) {
                                appearance.selectedContentColor.copy(alpha = 0.16f)
                        } else {
                                appearance.selectedContainerColor.copy(alpha = 0.18f)
                        }
        ) {
                Text(
                        text = text,
                        style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 8.5.sp,
                                lineHeight = 10.sp,
                                letterSpacing = 0.sp
                        ),
                        color =
                                if (selected) appearance.selectedContentColor
                                else appearance.titleColor.copy(alpha = 0.8f),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                )
        }
}

@Composable
private fun DrawerBottomShortcutRow(
        selectedItem: NavItem?,
        appearance: NavigationDrawerAppearance,
        isLandscape: Boolean,
        onNavItemClick: (NavItem) -> Unit
) {
        Row(
                modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                                horizontal = if (isLandscape) 6.dp else 8.dp,
                                vertical = if (isLandscape) 3.dp else 6.dp
                        ),
                horizontalArrangement = Arrangement.spacedBy(if (isLandscape) 4.dp else 5.dp),
                verticalAlignment = Alignment.CenterVertically
        ) {
                BottomShortcutDrawerItem(
                        modifier = Modifier.weight(1f),
                        item = NavItem.About,
                        selected = selectedItem == NavItem.About,
                        appearance = appearance,
                        isLandscape = isLandscape,
                        onClick = { onNavItemClick(NavItem.About) }
                )
                BottomShortcutDrawerItem(
                        modifier = Modifier.weight(1f),
                        item = NavItem.Help,
                        selected = selectedItem == NavItem.Help,
                        appearance = appearance,
                        isLandscape = isLandscape,
                        onClick = { onNavItemClick(NavItem.Help) }
                )
                BottomShortcutDrawerItem(
                        modifier = Modifier.weight(1f),
                        item = NavItem.Settings,
                        selected = selectedItem == NavItem.Settings,
                        appearance = appearance,
                        isLandscape = isLandscape,
                        onClick = { onNavItemClick(NavItem.Settings) }
                )
        }
}

@Composable
private fun BottomShortcutDrawerItem(
        modifier: Modifier = Modifier,
        item: NavItem,
        selected: Boolean,
        appearance: NavigationDrawerAppearance,
        isLandscape: Boolean,
        onClick: () -> Unit
) {
        val cardHeight = if (isLandscape) 42.dp else 54.dp
        val itemShape = RoundedCornerShape(10.dp)
        val selectedGlassOverlayColor =
                if (selected) {
                        appearance.selectedContainerColor.copy(alpha = 0.18f)
                } else {
                        Color.Transparent
                }
        val accentColor = appearance.selectedContentColor

        Surface(
                modifier =
                        modifier
                                .height(cardHeight)
                                .liquidGlass(
                                        enabled = appearance.buttonLiquidGlassEnabled,
                                        shape = itemShape,
                                        containerColor = appearance.buttonContainerColor,
                                        shadowElevation = if (selected) 6.dp else 4.dp,
                                        borderWidth = 0.5.dp,
                                        blurRadius = 12.dp,
                                        overlayAlphaBoost = 0.04f,
                                        enableLens = false
                                )
                                .clip(itemShape)
                                .background(selectedGlassOverlayColor),
                onClick = onClick,
                color =
                        if (appearance.buttonLiquidGlassEnabled) {
                                Color.Transparent
                        } else if (selected) {
                                appearance.selectedContainerColor
                        } else {
                                Color.Transparent
                        },
                shape = itemShape
        ) {
                Box(modifier = Modifier.fillMaxSize()) {
                        if (selected) {
                                Box(
                                        modifier = Modifier
                                                .align(Alignment.TopCenter)
                                                .fillMaxWidth(0.4f)
                                                .height(2.5.dp)
                                                .padding(top = 3.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(accentColor.copy(alpha = 0.7f))
                                )
                        }
                        Column(
                                modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 2.dp, vertical = if (isLandscape) 3.dp else 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                        ) {
                                Icon(
                                        imageVector = item.icon,
                                        contentDescription = null,
                                        tint =
                                                if (selected) appearance.selectedContentColor
                                                else appearance.itemColor,
                                        modifier = Modifier.size(if (isLandscape) 15.dp else 18.dp)
                                )
                                Spacer(modifier = Modifier.height(if (isLandscape) 1.dp else 3.dp))
                                Text(
                                        text = stringResource(id = item.titleResId),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = if (isLandscape) 10.sp else 10.5.sp,
                                                lineHeight = 11.sp,
                                                letterSpacing = 0.sp
                                        ),
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        textAlign = TextAlign.Center,
                                        color =
                                                if (selected) appearance.selectedContentColor
                                                else appearance.itemColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.fillMaxWidth()
                                )
                        }
                }
        }
}
