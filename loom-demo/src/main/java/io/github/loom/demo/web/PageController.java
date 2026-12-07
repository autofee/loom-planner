package io.github.loom.demo.web;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {

    private final ComponentCatalog catalog;

    public PageController(ComponentCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/")
    public String index() {
        return "index";
    }

    @GetMapping("/prompt-test")
    public String promptTest() {
        return "prompt-test";
    }

    @GetMapping("/quick-rule-step-test")
    public String quickRuleStepTest() {
        return "quick-rule-step-test";
    }

    @GetMapping("/components")
    public String components(Model model) {
        model.addAttribute("summary", catalog.summary());
        return "components/index";
    }

    @GetMapping("/components/tools")
    public String tools(Model model) {
        model.addAttribute("items", catalog.tools());
        return "components/tools";
    }

    @GetMapping("/components/builders")
    public String builders(Model model) {
        model.addAttribute("items", catalog.builders());
        return "components/builders";
    }

    @GetMapping("/components/providers")
    public String providers(Model model) {
        model.addAttribute("items", catalog.builderProviders());
        return "components/providers";
    }

    @GetMapping("/components/templates")
    public String templates(Model model) {
        model.addAttribute("items", catalog.templates());
        return "components/templates";
    }

    @GetMapping("/components/graphs")
    public String graphs(Model model) {
        model.addAttribute("items", catalog.graphs());
        return "components/graphs";
    }
}
