package io.github.loom.demo.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/loom/components")
public class ComponentController {

    private final ComponentCatalog catalog;

    public ComponentController(ComponentCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public Map<String, Object> components() {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("tools", catalog.tools());
        result.put("propellerBuilders", catalog.builders());
        result.put("propellerBuilderProviders", catalog.builderProviders());
        result.put("planTemplates", catalog.templates());
        result.put("graphDefinitions", catalog.graphs());
        return result;
    }
}
