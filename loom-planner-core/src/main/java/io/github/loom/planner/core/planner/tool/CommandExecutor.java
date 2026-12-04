package io.github.loom.planner.core.planner.tool;

import java.util.Map;

public interface CommandExecutor {

    Map<String, Object> execute(String command, String workingDir, long timeoutMs);
}
