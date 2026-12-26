package org.bytechen.rottenruins.content.index;

import net.minecraft.resources.ResourceLocation;

/**
 * 缄默索引的一条记录。
 *
 * <p>列表只看编号 / 标题 / 状态三样；正文不在这里——它是一份 Markdown 文档，
 * 由现成的阅读器渲染（支持标题、列表、引用和插图），路径规则见
 * {@code assets/rotten_ruins/markdown/<语言>/<document>.md}。</p>
 *
 * @param code     列表里显示的编号（如 {@code IX-0007}）
 * @param titleKey 条目标题的翻译键
 * @param stateKey 条目状态的翻译键
 * @param document 正文文档（不含语言前缀与扩展名）
 */
public record IndexEntry(String code, String titleKey, String stateKey, ResourceLocation document) {
}
