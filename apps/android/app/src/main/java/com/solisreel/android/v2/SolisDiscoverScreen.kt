package com.solisreel.android.v2

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SolisHotList(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentStart: Color,
    val accentEnd: Color,
    val entries: List<Pair<String, String>>
)

data class SolisStudioBrand(
    val id: String,
    val name: String,
    val engName: String,
    val category: String,
    val tagline: String,
    val accentStart: Color,
    val accentEnd: Color,
    val classics: List<String>
)

private val solisHotLists = listOf(
    SolisHotList(
        id = "cinema_now",
        title = "高分院线热映",
        subtitle = "豆瓣 / IMDb 近期口碑精选",
        accentStart = Color(0xFF4F46E5),
        accentEnd = Color(0xFF0EA5E9),
        entries = listOf(
            "沙丘2" to "8.3 · 科幻史诗",
            "奥本海默" to "8.8 · 传记巨制",
            "周处除三害" to "8.1 · 犯罪动作",
            "九龙城寨之围城" to "7.4 · 港产动作",
            "头脑特工队2" to "8.4 · 动画喜剧"
        )
    ),
    SolisHotList(
        id = "series_top",
        title = "口碑神剧必追",
        subtitle = "全球年度必看高分连续剧",
        accentStart = Color(0xFFEC4899),
        accentEnd = Color(0xFFF59E0B),
        entries = listOf(
            "幕府将军" to "8.4 · 历史权谋",
            "辐射" to "8.5 · 废土科幻",
            "三体" to "8.7 · 硬核科幻",
            "繁花" to "8.7 · 时代群像",
            "漫长的季节" to "9.4 · 悬疑神作"
        )
    ),
    SolisHotList(
        id = "anime_top",
        title = "殿堂级番剧榜",
        subtitle = "作画与剧情双巅峰动画",
        accentStart = Color(0xFF10B981),
        accentEnd = Color(0xFF06B6D4),
        entries = listOf(
            "葬送的芙莉莲" to "9.5 · 奇幻治愈",
            "进击的巨人" to "9.4 · 史诗神作",
            "鬼灭之刃" to "9.0 · 热血作画",
            "咒术回战" to "8.8 · 燃向动作",
            "孤独摇滚" to "9.1 · 音乐日常"
        )
    ),
    SolisHotList(
        id = "doc_top",
        title = "4K 纪录片殿堂",
        subtitle = "杜比视界与自然奇观",
        accentStart = Color(0xFF8B5CF6),
        accentEnd = Color(0xFF3B82F6),
        entries = listOf(
            "地球脉动" to "9.7 · BBC 4K",
            "蓝色星球" to "9.8 · 深海奇观",
            "史前星球" to "9.3 · Apple 4K",
            "河西走廊" to "9.7 · 历史人文",
            "舌尖上的中国" to "9.4 · 美食经典"
        )
    )
)

private val solisStudios = listOf(
    SolisStudioBrand("a24", "A24 独立制片", "A24 FILMS", "好莱坞", "先锋美学与奥斯卡黑马", Color(0xFF1E293B), Color(0xFF475569), listOf("瞬息全宇宙", "鲸", "过往人生", "仲夏夜惊魂", "月光男孩")),
    SolisStudioBrand("marvel", "漫威影业", "MARVEL STUDIOS", "好莱坞", "超级英雄宇宙大片", Color(0xFF991B1B), Color(0xFFEF4444), listOf("复仇者联盟4", "蜘蛛侠：英雄无归", "银河护卫队3", "钢铁侠", "洛基")),
    SolisStudioBrand("pixar", "皮克斯动画", "PIXAR", "好莱坞", "直击心灵的 3D 动画经典", Color(0xFF1D4ED8), Color(0xFF38BDF8), listOf("寻梦环游记", "心灵奇旅", "头脑特工队2", "机器人总动员", "飞屋环游记")),
    SolisStudioBrand("warner", "华纳兄弟", "WARNER BROS.", "好莱坞", "百年影史重磅商业巨制", Color(0xFF1E3A8A), Color(0xFF6366F1), listOf("盗梦空间", "星际穿越", "蝙蝠侠：黑暗骑士", "沙丘", "哈利·波特")),
    SolisStudioBrand("ghibli", "吉卜力工作室", "STUDIO GHIBLI", "日漫名社", "宫崎骏手绘奇幻世界", Color(0xFF065F46), Color(0xFF34D399), listOf("千与千寻", "龙猫", "哈尔的移动城堡", "幽灵公主", "你想活出怎样的人生")),
    SolisStudioBrand("ufotable", "飞碟社", "ufotable", "日漫名社", "经费燃烧的顶级光影特效", Color(0xFF581C87), Color(0xFFA855F7), listOf("鬼灭之刃", "Fate/Zero", "空之境界", "Fate/stay night")),
    SolisStudioBrand("mappa", "MAPPA 动画", "MAPPA", "日漫名社", "高能燃番与电影级分镜", Color(0xFF7C2D12), Color(0xFFF97316), listOf("进击的巨人 最终季", "咒术回战", "电锯人", "冰海战记")),
    SolisStudioBrand("kyoto", "京都动画", "KYOTO ANIMATION", "日漫名社", "极致细腻的青春与日常美学", Color(0xFF0F766E), Color(0xFF2DD4BF), listOf("紫罗兰永恒花园", "吹响！上低音号", "声之形", "冰菓")),
    SolisStudioBrand("netflix", "网飞原创", "NETFLIX", "流媒体", "全球同步爆款剧集与电影", Color(0xFF7F1D1D), Color(0xFFDC2626), listOf("怪奇物语", "黑暗荣耀", "鱿鱼游戏", "爱，死亡和机器人", "纸钞屋")),
    SolisStudioBrand("appletv", "Apple TV+", "APPLE ORIGINALS", "流媒体", "极高码率杜比视界科幻剧", Color(0xFF111827), Color(0xFF374151), listOf("人生切割术", "羊毛战记", "基地", "足球教练", "流人")),
    SolisStudioBrand("hbo", "HBO 出品", "HBO MAX", "流媒体", "美剧品质天花板与史诗神作", Color(0xFF312E81), Color(0xFF7C3AED), listOf("权力的游戏", "最后生还者", "切尔诺贝利", "继承之战", "西部世界")),
    SolisStudioBrand("disney", "迪士尼+", "DISNEY+", "流媒体", "全家欢奇幻与星球大战宇宙", Color(0xFF0C4A6E), Color(0xFF0284C7), listOf("曼达洛人", "安多", "疯狂动物城", "冰雪奇缘")),
    SolisStudioBrand("milkyway", "银河映像", "MILKYWAY IMAGE", "华语精品", "杜琪峰宿命论港片巅峰", Color(0xFF27272A), Color(0xFF71717A), listOf("暗战", "枪火", "黑社会", "神探", "PTU")),
    SolisStudioBrand("lightchaser", "追光动画", "LIGHT CHASER", "华语精品", "新国风东方奇幻动画", Color(0xFF9A3412), Color(0xFFF59E0B), listOf("长安三万里", "白蛇：缘起", "新神榜：杨戬", "白蛇：浮生")),
    SolisStudioBrand("daylight", "正午阳光", "DAYLIGHT", "华语精品", "国剧匠心品质金字招牌", Color(0xFF713F12), Color(0xFFEAB308), listOf("琅琊榜", "大江大河", "山海情", "父母爱情", "开端")),
    SolisStudioBrand("tvb", "TVB 翡翠台", "TVB HONG KONG", "华语精品", "经典港剧与金庸武侠记忆", Color(0xFF1E40AF), Color(0xFF10B981), listOf("新闻女王", "使徒行者", "寻秦记", "金枝欲孽", "大时代"))
)

@Composable
fun SolisDiscoverScreen(
    onSearchKeyword: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val categories = remember { listOf("全部", "好莱坞", "日漫名社", "流媒体", "华语精品") }
    var selectedCategory by remember { mutableStateOf("全部") }
    var activeStudio by remember { mutableStateOf<SolisStudioBrand?>(null) }

    val filteredStudios = remember(selectedCategory) {
        if (selectedCategory == "全部") solisStudios else solisStudios.filter { it.category == selectedCategory }
    }

    if (activeStudio != null) {
        val studio = activeStudio!!
        AlertDialog(
            onDismissRequest = { activeStudio = null },
            title = {
                Column {
                    Text(studio.name, fontWeight = FontWeight.Bold)
                    Text(studio.tagline, fontSize = 12.sp, color = cs.onSurfaceVariant)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("点击任意代表作立即全网搜索并秒播：", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    studio.classics.forEachIndexed { idx, work ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = cs.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.2f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeStudio = null
                                    onSearchKeyword(work)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = cs.primary,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.width(22.dp)
                                )
                                Text(
                                    text = work,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "搜索",
                                    tint = cs.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val kw = studio.name
                    activeStudio = null
                    onSearchKeyword(kw)
                }) {
                    Text("搜索该厂牌全部")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeStudio = null }) { Text("关闭") }
            }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 62.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "发现 · 曜影策展",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = cs.onBackground
                )
                Text(
                    text = "高分榜单与全球知名影视厂牌，点选即刻全网聚搜",
                    fontSize = 13.sp,
                    color = cs.onSurfaceVariant
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.LocalFireDepartment, contentDescription = null, tint = Color(0xFFF97316), modifier = Modifier.size(20.dp))
                    Text("实时口碑热榜", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(solisHotLists, key = { it.id }) { list ->
                        Box(
                            modifier = Modifier
                                .width(276.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(list.accentStart.copy(alpha = 0.88f), list.accentEnd.copy(alpha = 0.72f))
                                    )
                                )
                                .border(1.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(22.dp))
                                .padding(14.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(list.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(list.subtitle, color = Color.White.copy(alpha = 0.82f), fontSize = 11.sp)
                                    }
                                    Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFDE047), modifier = Modifier.size(20.dp))
                                }
                                list.entries.forEachIndexed { idx, (name, tag) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.Black.copy(alpha = 0.22f))
                                            .clickable { onSearchKeyword(name) }
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            color = if (idx == 0) Color(0xFFFDE047) else Color.White.copy(alpha = 0.8f),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 12.sp,
                                            modifier = Modifier.width(18.dp)
                                        )
                                        Text(
                                            text = name,
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = tag,
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 11.sp,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Filled.MovieFilter, contentDescription = null, tint = cs.primary, modifier = Modifier.size(20.dp))
                    Text("全球精选影视厂牌", fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        val active = cat == selectedCategory
                        Surface(
                            shape = CircleShape,
                            color = if (active) cs.primary else cs.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, if (active) cs.primary else cs.outline.copy(alpha = 0.25f)),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat,
                                color = if (active) cs.onPrimary else cs.onSurface,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        val studioRows = filteredStudios.chunked(2)
        items(studioRows) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { studio ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(114.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(studio.accentStart, studio.accentEnd)
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                            .clickable { activeStudio = studio }
                            .padding(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = studio.engName,
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Filled.ChevronRight,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.85f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = studio.name,
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = studio.tagline,
                                    color = Color.White.copy(alpha = 0.84f),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
