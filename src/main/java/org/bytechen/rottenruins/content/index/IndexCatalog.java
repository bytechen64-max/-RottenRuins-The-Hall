package org.bytechen.rottenruins.content.index;

import net.minecraft.resources.ResourceLocation;
import org.bytechen.rottenruins.HallMod;

import java.util.List;

/**
 * 缄默索引的条目表。
 *
 * <p>条目是静态内容：编号、标题键、状态键与正文文档 id 在这里排好。
 * 正文走现成的 Markdown 阅读器，所以不需要网络同步，也不需要服务端参与。
 * 将来条目改成"查到才解锁"时，把这张表换成由菜单同步的可变列表，
 * 界面侧的读取入口（{@link #entries()}）保持不变。</p>
 */
public final class IndexCatalog {

    private static final List<IndexEntry> ENTRIES = List.of(
            new IndexEntry(
                    "IX-0007",
                    "gui.rotten_ruins.index_query.entry.source_charge.title",
                    "gui.rotten_ruins.index_query.entry.source_charge.state",
                    ResourceLocation.fromNamespaceAndPath(HallMod.MODID, "index/source_charge")));

    private IndexCatalog() {
    }

    /** 全部条目，按列表显示顺序排列。 */
    public static List<IndexEntry> entries() {
        return ENTRIES;
    }
}
