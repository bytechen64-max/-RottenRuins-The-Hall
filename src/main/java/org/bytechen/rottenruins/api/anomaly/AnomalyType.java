package org.bytechen.rottenruins.api.anomaly;

/**
 * 异常类型枚举 —— 定义所有异常种类。
 * 新增异常类型只需添加枚举常量并在平台效果解析器中接入即可。
 */
public enum AnomalyType {
    HEAT("heat", 10, 0xE05A9A),
    COLD("cold", 10, 0x4F7BFF),
    ACID("acid", 10, 0xBCCB1D),
    COLLAPSE("collapse", 10, 0xE8663A);

    private final String id;
    private final int maxProgress;
    private final int color;

    AnomalyType(String id, int maxProgress, int color) {
        this.id = id;
        this.maxProgress = maxProgress;
        this.color = color;
    }

    public String getId() {
        return id;
    }

    /** 异常进度上限（满层触发阈值） */
    public int getMaxProgress() {
        return maxProgress;
    }

    /** 适应 Buff 时长（tick），默认 15s = 300 tick */
    public int getAdaptationDurationTicks() {
        return 300;
    }

    /** 各异常的主色调（图标取色），用于文本着色 */
    public int getColor() {
        return color;
    }
}
