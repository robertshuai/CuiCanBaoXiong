package io.github.robertshuai.gemguild.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.robertshuai.gemguild.core.TokenType

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RulesScreen(onBack: () -> Unit) {
    val sections = listOf(
        "宝熊王国六大晶币与三级产业" to
            "· 五色宝晶：绯莓晶（莓）、冰海晶（海）、翠竹晶（竹）、星紫晶（星）、霜月晶（月）\n" +
            "· 万能货币：蜜珀金（熊爪金珀币，预留发展牌时获赠，可替代任意颜色宝晶）\n" +
            "· 三级产业：1级·采掘熊洞（40张）、2级·宝熊工坊（30张）、3级·皇室熊殿（20张）\n" +
            "· 十大宝熊贵宾：铁掌·布朗、白浪·诺亚、滚滚·青筠、夜爪·奥罗等 10 位熊族名流（每位 +3 声望分）",
        "2~6 人资源自动缩放配置" to
            "· 2人：每色宝晶 4 枚、蜜珀金 5 枚、宝熊贵宾 3 位、每级翻开 4 张\n" +
            "· 3人：每色宝晶 5 枚、蜜珀金 5 枚、宝熊贵宾 4 位、每级翻开 4 张\n" +
            "· 4人：每色宝晶 7 枚、蜜珀金 5 枚、宝熊贵宾 5 位、每级翻开 4 张\n" +
            "· 5人：每色宝晶 8 枚、蜜珀金 6 枚、宝熊贵宾 6 位、每级翻开 5 张\n" +
            "· 6人：每色宝晶 10 枚、蜜珀金 7 枚、宝熊贵宾 7 位、每级翻开 5 张",
        "AI 宝熊陪玩与免码公开窝" to
            "房主可在集结厅添加「见习熊 AI」（憨憨棕熊、贪吃蜜熊等）或「熊大师 AI」（精算熊猫、极光熊王等），支持 1 人单机畅玩或多人混编。公开窝支持免输加入码一键入座。",
        "每回合主动作（四选一）" to
            "1. 拿取 3 种不同颜色宝晶（库存不足 3 种时须拿尽可用不同色）。\n" +
            "2. 拿取同色宝晶 2 枚（拿取前该色库存须至少 4 枚）。\n" +
            "3. 预留 1 张公开产业牌或盲留某级牌顶（最多 3 张；蜜珀金有余则获赠 1 枚）。\n" +
            "4. 购买公开牌或自己的预留牌（先扣永久折扣，再耗对应宝晶，不足部分自动用蜜珀金补足）。",
        "回合结束与熊王加冕（15分终局）" to
            "手中宝晶含蜜珀金超 10 枚须自选退还；永久折扣达标将自动或自选迎来 1 位宝熊贵宾拜访（不消耗卡牌）。任一玩家达 15 分后打完当前轮确保所有座位行动次数相同；总分最高者加冕璀璨熊王（同分则已购牌更少者胜）。"
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BearCrownIcon(size = 24.dp)
            Text(
                text = "璀璨宝熊 · 宝熊王国图鉴与规则",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            FlowRow(
                modifier = Modifier.padding(12.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TokenType.entries.forEach { token ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TokenVectorIcon(token = token, size = 18.dp)
                        Text(token.displayName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        sections.forEach { (title, body) ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("返回")
        }
    }
}
