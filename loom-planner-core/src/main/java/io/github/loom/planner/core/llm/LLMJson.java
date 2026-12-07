package io.github.loom.planner.core.llm;

public final class LLMJson {

    private LLMJson() {
    }

    public static String strip(String text) {
        if (text == null) {
            return "";
        }
        String value = text.trim();
        if (value.startsWith("```")) {
            int firstLine = value.indexOf('\n');
            if (firstLine > 0) {
                value = value.substring(firstLine + 1);
            }
            int fence = value.lastIndexOf("```");
            if (fence >= 0) {
                value = value.substring(0, fence);
            }
        }
        return value.trim();
    }
}
