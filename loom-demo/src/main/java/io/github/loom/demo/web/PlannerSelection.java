package io.github.loom.demo.web;

import org.springframework.stereotype.Component;

@Component
public class PlannerSelection {

    public static final String DEFAULT = "mainPlanner";

    private final ThreadLocal<String> current = new ThreadLocal<>();

    public void select(String planner) {
        current.set(planner == null || planner.isBlank() ? DEFAULT : planner);
    }

    public String current() {
        String value = current.get();
        return value == null || value.isBlank() ? DEFAULT : value;
    }

    public void clear() {
        current.remove();
    }
}
