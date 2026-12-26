package com.solisreel.android.v2

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SolisV2SettingsHub(
    legacySettingsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    var searchQuery by remember { mutableStateOf("") }
    var showLegacyFullSettings by remember { mutableStateOf(false) }
    var previewPosterEffect by remember { mutableStateOf<SolisPosterEntrance?>(null) }
    var previewLaunchEffect by remember { mutableStateOf<SolisLaunchTransition?>(null) }

    if (showLegacyFullSettings) {
        Column(modifier = modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 56.dp, start = 14.dp, end = 14.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("完整系统与资源设置", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                TextButton(onClick = { showLegacyFullSettings = false }) {
                    Text("返回 2.0 中心")
                }
            }
            legacySettingsContent()
        }
        return
    }

    previewPosterEffect?.let { eff ->
        SolisEffectPreviewDialog(
            title = "海报进场特效",
            effectLabel = eff.label,
            effectDesc = eff.desc,
            isLaunchTransition = false,
            posterStyle = eff,
            onDismiss = { previewPosterEffect = null }
        )
    }

    previewLaunchEffect?.let { eff ->
        SolisEffectPreviewDialog(
            title = "播放启动过渡",
            effectLabel = eff.label,
            effectDesc = eff.desc,
            isLaunchTransition = true,
            launchStyle = eff,
            onDismiss = { previewLaunchEffect = null }
        )
    }

    val q = searchQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean {
        if (q.isEmpty()) return true
        return keywords.any { it.lowercase().contains(q) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 62.dp, bottom = 108.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "我的 · 曜影 2.0 控制台",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("搜索设置项（如：液态玻璃、OLED、预热、广告、网盘、WebDAV）", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "清除")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (matches("订阅", "源", "网盘", "emby", "jellyfin", "plex", "webdav", "同步", "音乐", "更新", "主题", "字体", "弹幕", "解码", "全部", "高级")) {
            item {
                SolisLiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLegacyFullSettings = true }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("订阅源 / 网盘 / 媒体库 / 云同步 / 主题", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                "管理 TVBox 订阅、5 大网盘、Emby/Jellyfin/Plex、WebDAV 同步、在线加速更新与全部高级项",
                                fontSize = 12.sp,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = cs.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                "进入",
                                color = cs.primary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        if (matches("液态", "玻璃", "oled", "纯黑", "透明", "折射", "外观", "视觉", "背景")) {
            item {
                SolisLiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            Text("液态玻璃与外观质感", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        V2SwitchRow(
                            title = "OLED 纯黑背景模式",
                            subtitle = "暗色模式下启用真正 #000000 纯黑底色，极度省电且对比度拉满",
                            checked = SolisV2Prefs.oledPureBlack,
                            onCheckedChange = { SolisV2Prefs.setOledPureBlack(context, it) }
                        )

                        V2SwitchRow(
                            title = "液态玻璃悬浮材质",
                            subtitle = "底部导航舱与卡片启用半透明折射高光玻璃质感",
                            checked = SolisV2Prefs.liquidGlassEnabled,
                            onCheckedChange = { SolisV2Prefs.setLiquidGlassEnabled(context, it) }
                        )

                        if (SolisV2Prefs.liquidGlassEnabled) {
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("玻璃不透明度", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text("${(SolisV2Prefs.glassOpacity * 100).toInt()}%", fontSize = 12.sp, color = cs.primary)
                                }
                                Slider(
                                    value = SolisV2Prefs.glassOpacity,
                                    onValueChange = { SolisV2Prefs.setGlassOpacity(context, it) },
                                    valueRange = 0.45f..0.94f
                                )
                            }
                            Column {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("边缘折射高光强度", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                    Text("${(SolisV2Prefs.glassRefraction * 100).toInt()}%", fontSize = 12.sp, color = cs.primary)
                                }
                                Slider(
                                    value = SolisV2Prefs.glassRefraction,
                                    onValueChange = { SolisV2Prefs.setGlassRefraction(context, it) },
                                    valueRange = 0.08f..0.65f
                                )
                            }
                        }
                    }
                }
            }
        }

        if (matches("特效", "动画", "进场", "启动", "过渡", "海报", "预览")) {
            item {
                SolisLiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.PlayCircleOutline, contentDescription = null, tint = cs.tertiary, modifier = Modifier.size(18.dp))
                            Text("动效引擎（点击预览实时效果）", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        Text("海报进场特效（6 种）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SolisPosterEntrance.entries) { eff ->
                                val selected = SolisV2Prefs.posterEntrance == eff
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) cs.primary else cs.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, if (selected) cs.primary else cs.outline.copy(alpha = 0.25f)),
                                    modifier = Modifier.clickable {
                                        SolisV2Prefs.setPosterEntrance(context, eff)
                                        if (eff != SolisPosterEntrance.NONE) previewPosterEffect = eff
                                    }
                                ) {
                                    Text(
                                        text = eff.label,
                                        color = if (selected) cs.onPrimary else cs.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(2.dp))
                        Text("播放启动过渡特效（8 种）", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SolisLaunchTransition.entries) { eff ->
                                val selected = SolisV2Prefs.launchTransition == eff
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) cs.primary else cs.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, if (selected) cs.primary else cs.outline.copy(alpha = 0.25f)),
                                    modifier = Modifier.clickable {
                                        SolisV2Prefs.setLaunchTransition(context, eff)
                                        if (eff != SolisLaunchTransition.NONE) previewLaunchEffect = eff
                                    }
                                ) {
                                    Text(
                                        text = eff.label,
                                        color = if (selected) cs.onPrimary else cs.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (matches("播放", "预热", "秒开", "切台", "隧道", "广告", "m3u8", "徽标", "4k", "杜比", "hdr")) {
            item {
                SolisLiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    elevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Bolt, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                            Text("极速起播内核与画质徽标", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }

                        V2SwitchRow(
                            title = "Media3 内核常驻预热",
                            subtitle = "启动时后台预建点播与直播双引擎实例，大幅缩短首帧起播与切台耗时",
                            checked = SolisV2Prefs.prewarmEnabled,
                            onCheckedChange = { SolisV2Prefs.setPrewarmEnabled(context, it) }
                        )

                        V2SwitchRow(
                            title = "实时画质 / 杜比 / 编码徽标",
                            subtitle = "播放时自动识别并展示 4K/8K、Dolby Vision、HDR、HEVC、AV1、Atmos 标识",
                            checked = SolisV2Prefs.showMediaBadges,
                            onCheckedChange = { SolisV2Prefs.setShowMediaBadges(context, it) }
                        )

                        V2SwitchRow(
                            title = "M3U8 切片插播广告净化",
                            subtitle = "自动检测并剔除常见 #EXT-X-DISCONTINUITY 广告分片",
                            checked = SolisV2Prefs.m3u8AdFilterEnabled,
                            onCheckedChange = { SolisV2Prefs.setM3u8AdFilterEnabled(context, it) }
                        )

                        V2SwitchRow(
                            title = "硬件隧道模式（Tunneling）",
                            subtitle = "部分高端安卓电视与旗舰机开启后 4K HDR 帧同步更稳（如花屏请关闭）",
                            checked = SolisV2Prefs.tunnelingEnabled,
                            onCheckedChange = { SolisV2Prefs.setTunnelingEnabled(context, it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun V2SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
