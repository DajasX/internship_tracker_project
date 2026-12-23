package com.tracker.web;

import com.tracker.service.StatisticsService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Page with statistics. */
@Controller
public class StatisticsController {
    private final StatisticsService statistics;

    public StatisticsController(StatisticsService statistics) {
        this.statistics = statistics;
    }

    @GetMapping("/statistics")
    public String statistics(Model model) {
        model.addAttribute("stats", statistics.calculate());
        return "statistics";
    }
}
