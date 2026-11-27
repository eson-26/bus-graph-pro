package com.wuhanbus.pro.support;

/** 把用户输入里的 LIKE 通配符转义成字面量，防止 % 和 _ 被当成通配符。 */
public final class LikeEscaper {

    private LikeEscaper() {
    }

    public static String escape(String input) {
        return input.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
