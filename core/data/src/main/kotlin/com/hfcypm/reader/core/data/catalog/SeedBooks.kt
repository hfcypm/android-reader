package com.hfcypm.reader.core.data.catalog

import com.hfcypm.reader.core.database.entity.BookEntity

/** Offline seed catalog. Replace with remote catalog + Room SWR when a backend is ready. */
internal object SeedBooks {
    val all = listOf(
        BookEntity("renjian", "人间草木", "汪曾祺", "草木有本心，何求美人折。寻常日子里的一花一木，皆是值得细读的温柔。", "散文", 0xFF61785A, 9.1, 36, 320, false, 0),
        BookEntity("night", "夜晚的潜水艇", "陈春成", "在想象力的深蓝海域里，每一次下潜，都可能遇见另一个自己。", "小说", 0xFF3F5968, 8.9, 68, 280, true, 1),
        BookEntity("ditang", "我与地坛", "史铁生", "在古园的檐雨与蝉鸣之间，重新理解命运、母爱与活着。", "散文", 0xFF9A7054, 9.3, 100, 240, false, 2),
        BookEntity("zhishi", "置身事内", "兰小欢", "从地方政府的视角出发，看懂中国经济运行背后的逻辑与代价。", "社科", 0xFFB08A46, 9.0, 22, 420, false, 3),
        BookEntity("flowers", "献给阿尔吉侬的花束", "丹尼尔·凯斯", "一场关于智力、尊严与爱的实验，也是一封写给温柔的心书。", "科幻", 0xFF786786, 9.4, 0, 360, false, 4),
        BookEntity("kafka", "海边的卡夫卡", "村上春树", "少年穿越隐喻的森林，在风暴尽头寻找遗失的自己。", "小说", 0xFF496D68, 8.8, 0, 390, false, 5),
    )
}
